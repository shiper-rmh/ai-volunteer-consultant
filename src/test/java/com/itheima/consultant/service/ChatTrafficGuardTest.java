package com.itheima.consultant.service;

import org.junit.jupiter.api.Test;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;

class ChatTrafficGuardTest {

    @Test
    void rejectWhenConcurrentRequestsAreFull() {
        ChatTrafficGuard guard = new ChatTrafficGuard(true, 1, 10, 60, Clock.systemUTC());

        ChatTrafficGuard.Lease first = guard.tryAcquire("user-1");
        ChatTrafficGuard.Lease second = guard.tryAcquire("user-2");

        assertThat(first.isAllowed()).isTrue();
        assertThat(second.isAllowed()).isFalse();
        assertThat(second.getRejectionMessage()).contains("咨询人数较多");

        first.close();

        ChatTrafficGuard.Lease third = guard.tryAcquire("user-2");
        assertThat(third.isAllowed()).isTrue();
        third.close();
    }

    @Test
    void rejectWhenSingleUserRequestsTooFrequently() {
        ChatTrafficGuard guard = new ChatTrafficGuard(true, 10, 2, 60, Clock.systemUTC());

        ChatTrafficGuard.Lease first = guard.tryAcquire("same-user");
        ChatTrafficGuard.Lease second = guard.tryAcquire("same-user");
        ChatTrafficGuard.Lease third = guard.tryAcquire("same-user");

        assertThat(first.isAllowed()).isTrue();
        assertThat(second.isAllowed()).isTrue();
        assertThat(third.isAllowed()).isFalse();
        assertThat(third.getRejectionMessage()).contains("提问太频繁");

        first.close();
        second.close();
    }
}
