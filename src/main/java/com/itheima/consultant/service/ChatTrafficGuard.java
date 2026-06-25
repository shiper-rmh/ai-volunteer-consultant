package com.itheima.consultant.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class ChatTrafficGuard {
    private static final String BUSY_MESSAGE = "当前咨询人数较多，请稍后再试。";
    private static final String RATE_LIMIT_MESSAGE = "你的提问太频繁，请稍后再试。";

    private final boolean enabled;
    private final Semaphore concurrentRequests;
    private final int perUserMaxRequests;
    private final long perUserWindowMillis;
    private final Clock clock;
    private final Map<String, UserRequestWindow> userWindows = new ConcurrentHashMap<>();

    @Autowired
    public ChatTrafficGuard(@Value("${app.ai-guard.enabled:true}") boolean enabled,
                            @Value("${app.ai-guard.max-concurrent-requests:20}") int maxConcurrentRequests,
                            @Value("${app.ai-guard.per-user-max-requests:5}") int perUserMaxRequests,
                            @Value("${app.ai-guard.per-user-window-seconds:60}") long perUserWindowSeconds) {
        this(enabled, maxConcurrentRequests, perUserMaxRequests, perUserWindowSeconds, Clock.systemUTC());
    }

    ChatTrafficGuard(boolean enabled, int maxConcurrentRequests, int perUserMaxRequests,
                     long perUserWindowSeconds, Clock clock) {
        this.enabled = enabled;
        this.concurrentRequests = new Semaphore(Math.max(1, maxConcurrentRequests));
        this.perUserMaxRequests = Math.max(1, perUserMaxRequests);
        this.perUserWindowMillis = Duration.ofSeconds(Math.max(1, perUserWindowSeconds)).toMillis();
        this.clock = clock;
    }

    public Lease tryAcquire(String userKey) {
        if (!enabled) {
            return Lease.allowed(null);
        }

        long now = clock.millis();
        cleanupExpiredWindows(now);

        UserRequestWindow userWindow = userWindows.computeIfAbsent(userKey, key -> new UserRequestWindow(now));
        if (!userWindow.tryConsume(now, perUserWindowMillis, perUserMaxRequests)) {
            return Lease.rejected(RATE_LIMIT_MESSAGE);
        }

        if (!concurrentRequests.tryAcquire()) {
            return Lease.rejected(BUSY_MESSAGE);
        }

        return Lease.allowed(concurrentRequests::release);
    }

    private void cleanupExpiredWindows(long now) {
        long expirationMillis = perUserWindowMillis * 2;
        userWindows.entrySet().removeIf(entry -> entry.getValue().isExpired(now, expirationMillis));
    }

    public static class Lease implements AutoCloseable {
        private final boolean allowed;
        private final String rejectionMessage;
        private final Runnable releaseCallback;
        private final AtomicBoolean closed = new AtomicBoolean(false);

        private Lease(boolean allowed, String rejectionMessage, Runnable releaseCallback) {
            this.allowed = allowed;
            this.rejectionMessage = rejectionMessage;
            this.releaseCallback = releaseCallback;
        }

        static Lease allowed(Runnable releaseCallback) {
            return new Lease(true, null, releaseCallback);
        }

        static Lease rejected(String rejectionMessage) {
            return new Lease(false, rejectionMessage, null);
        }

        public boolean isAllowed() {
            return allowed;
        }

        public String getRejectionMessage() {
            return rejectionMessage;
        }

        @Override
        public void close() {
            if (releaseCallback != null && closed.compareAndSet(false, true)) {
                releaseCallback.run();
            }
        }
    }

    private static class UserRequestWindow {
        private long windowStartMillis;
        private long lastAccessMillis;
        private int requestCount;

        private UserRequestWindow(long now) {
            this.windowStartMillis = now;
            this.lastAccessMillis = now;
        }

        private synchronized boolean tryConsume(long now, long windowMillis, int maxRequests) {
            if (now - windowStartMillis >= windowMillis) {
                windowStartMillis = now;
                requestCount = 0;
            }

            lastAccessMillis = now;
            if (requestCount >= maxRequests) {
                return false;
            }

            requestCount++;
            return true;
        }

        private synchronized boolean isExpired(long now, long expirationMillis) {
            return now - lastAccessMillis >= expirationMillis;
        }
    }
}
