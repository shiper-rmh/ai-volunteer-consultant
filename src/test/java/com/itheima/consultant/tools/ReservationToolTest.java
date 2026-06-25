package com.itheima.consultant.tools;

import com.itheima.consultant.pojo.Reservation;
import com.itheima.consultant.service.ReservationService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReservationToolTest {

    @Test
    void returnNonBlankMessageWhenAddReservationFailsUnexpectedly() {
        ReservationService reservationService = mock(ReservationService.class);
        doThrow(new RuntimeException()).when(reservationService).insert(any(Reservation.class));
        ReservationTool tool = new ReservationTool(reservationService);

        String result = tool.addReservation("小王", "男", "13800000001",
                "2026-06-15T14:30", "陕西", 580);

        assertThat(result).isNotBlank();
        assertThat(result).contains("预约失败");
    }

    @Test
    void returnNonBlankMessageWhenFindReservationFailsUnexpectedly() {
        ReservationService reservationService = mock(ReservationService.class);
        when(reservationService.findByPhone("13800000001")).thenThrow(new RuntimeException());
        ReservationTool tool = new ReservationTool(reservationService);

        String result = tool.findReservation("13800000001");

        assertThat(result).isNotBlank();
        assertThat(result).contains("查询失败");
    }
}
