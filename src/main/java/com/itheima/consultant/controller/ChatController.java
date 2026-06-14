package com.itheima.consultant.controller;

import com.itheima.consultant.aiservice.ConsultantService;
import com.itheima.consultant.dto.ChatRequest;
import com.itheima.consultant.service.ChatTrafficGuard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.TimeoutException;

@RestController
public class ChatController {
    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final ConsultantService consultantService;
    private final ChatTrafficGuard chatTrafficGuard;
    private final int maxMessageLength;
    private final Duration requestTimeout;

    public ChatController(ConsultantService consultantService,
                          ChatTrafficGuard chatTrafficGuard,
                          @Value("${app.chat.max-message-length:4000}") int maxMessageLength,
                          @Value("${app.ai-guard.request-timeout-seconds:60}") long requestTimeoutSeconds) {
        this.consultantService = consultantService;
        this.chatTrafficGuard = chatTrafficGuard;
        this.maxMessageLength = maxMessageLength;
        this.requestTimeout = Duration.ofSeconds(Math.max(1, requestTimeoutSeconds));
    }

    @PostMapping(value = "/chat", consumes = MediaType.APPLICATION_JSON_VALUE, produces = "text/plain;charset=UTF-8")
    public Flux<String> chat(@RequestBody ChatRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请求体不能为空");
        }
        return streamChat(request.getMemoryId(), request.getMessage());
    }

    @GetMapping(value = "/chat", produces = "text/plain;charset=UTF-8")
    public Flux<String> chatByQuery(@RequestParam String memoryId, @RequestParam String message) {
        return streamChat(memoryId, message);
    }

    private Flux<String> streamChat(String memoryId, String message) {
        String normalizedMemoryId = requireText(memoryId, "memoryId");
        String normalizedMessage = requireText(message, "message");
        if (normalizedMessage.length() > maxMessageLength) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "message长度不能超过" + maxMessageLength);
        }

        return Flux.defer(() -> {
            ChatTrafficGuard.Lease lease = chatTrafficGuard.tryAcquire(normalizedMemoryId);
            if (!lease.isAllowed()) {
                return Flux.just(lease.getRejectionMessage());
            }

            try {
                return consultantService.chat(normalizedMemoryId, normalizedMessage)
                        .timeout(requestTimeout)
                        .onErrorResume(this::fallback)
                        .doFinally(signalType -> lease.close());
            } catch (RuntimeException e) {
                lease.close();
                return fallback(e);
            }
        });
    }

    private String requireText(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, fieldName + "不能为空");
        }
        return value.trim();
    }

    private Flux<String> fallback(Throwable error) {
        if (isTimeout(error)) {
            log.warn("Chat request timed out", error);
            return Flux.just("抱歉，本次响应超时，请稍后重试或简化问题。");
        }
        if (isRateLimit(error)) {
            log.warn("Upstream model rate limited the request", error);
            return Flux.just("当前AI服务请求过于频繁，请稍后再试。");
        }

        log.warn("Chat request failed", error);
        return Flux.just("抱歉，AI服务暂时不可用，请稍后再试。");
    }

    private boolean isTimeout(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof TimeoutException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private boolean isRateLimit(Throwable error) {
        Throwable current = error;
        while (current != null) {
            String message = current.getMessage();
            if (message != null) {
                String normalizedMessage = message.toLowerCase(Locale.ROOT);
                if (normalizedMessage.contains("429")
                        || normalizedMessage.contains("too many requests")
                        || normalizedMessage.contains("rate limit")
                        || normalizedMessage.contains("限流")
                        || normalizedMessage.contains("请求过于频繁")) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }
}
