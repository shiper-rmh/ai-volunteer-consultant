package com.itheima.consultant;

import com.itheima.consultant.mapper.ReservationMapper;
import com.itheima.consultant.pojo.Reservation;
import com.itheima.consultant.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReservationServiceTest {
    private ReservationMapper reservationMapper;
    private ReservationService reservationService;

    @BeforeEach
    void setUp() {
        reservationMapper = mock(ReservationMapper.class);
        reservationService = new ReservationService(reservationMapper);
    }

    @Test
    void insertValidReservation() {
        Reservation reservation = new Reservation(null, "小王", "男", "13800000001",
                LocalDateTime.now(), "上海", 580);
        when(reservationMapper.findByPhone("13800000001")).thenReturn(null);

        reservationService.insert(reservation);

        verify(reservationMapper).insert(reservation);
    }

    @Test
    void rejectInvalidPhone() {
        Reservation reservation = new Reservation(null, "小王", "男", "123",
                LocalDateTime.now(), "上海", 580);

        assertThatThrownBy(() -> reservationService.insert(reservation))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("手机号格式不正确");
    }

    @Test
    void rejectOutOfRangeScore() {
        Reservation reservation = new Reservation(null, "小王", "男", "13800000001",
                LocalDateTime.now(), "上海", 900);

        assertThatThrownBy(() -> reservationService.insert(reservation))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("预估分数");
    }
}
