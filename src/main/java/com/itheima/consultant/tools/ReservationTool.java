package com.itheima.consultant.tools;

import com.itheima.consultant.pojo.Reservation;
import com.itheima.consultant.service.ReservationService;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

@Component
public class ReservationTool {
    private static final Logger log = LoggerFactory.getLogger(ReservationTool.class);

    private final ReservationService reservationService;

    public ReservationTool(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @Tool("预约志愿填报服务")
    public String addReservation(
            @P("考生姓名") String name,
            @P("考生性别") String gender,
            @P("考生手机号") String phone,
            @P("预约沟通时间,格式为: yyyy-MM-dd'T'HH:mm") String communicationTime,
            @P("考生所在省份") String province,
            @P("考生预估分数") Integer estimatedScore
    ) {
        try {
            Reservation reservation = new Reservation(
                    null,
                    name,
                    gender,
                    phone,
                    LocalDateTime.parse(communicationTime),
                    province,
                    estimatedScore
            );
            reservationService.insert(reservation);
            return "预约成功，手机号：" + reservation.getPhone() + "，沟通时间：" + reservation.getCommunicationTime();
        } catch (DateTimeParseException e) {
            return "预约失败：预约沟通时间格式应为 yyyy-MM-dd'T'HH:mm，例如 2026-06-15T14:30";
        } catch (IllegalArgumentException e) {
            return "预约失败：" + e.getMessage();
        } catch (RuntimeException e) {
            log.warn("Failed to add reservation through AI tool", e);
            return "预约失败：系统暂时无法保存预约信息，请稍后重试。";
        }
    }

    @Tool("根据考生手机号查询预约单")
    public String findReservation(@P("考生手机号") String phone) {
        try {
            Reservation reservation = reservationService.findByPhone(phone);
            if (reservation == null) {
                return "未查询到该手机号的预约记录";
            }
            return "预约信息：姓名=" + reservation.getName()
                    + "，性别=" + reservation.getGender()
                    + "，手机号=" + reservation.getPhone()
                    + "，沟通时间=" + reservation.getCommunicationTime()
                    + "，省份=" + reservation.getProvince()
                    + "，预估分数=" + reservation.getEstimatedScore();
        } catch (IllegalArgumentException e) {
            return "查询失败：" + e.getMessage();
        } catch (RuntimeException e) {
            log.warn("Failed to find reservation through AI tool", e);
            return "查询失败：系统暂时无法读取预约信息，请稍后重试。";
        }
    }
}
