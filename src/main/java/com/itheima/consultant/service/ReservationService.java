package com.itheima.consultant.service;

import com.itheima.consultant.mapper.ReservationMapper;
import com.itheima.consultant.pojo.Reservation;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Objects;
import java.util.regex.Pattern;

@Service
public class ReservationService {
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final int MIN_SCORE = 0;
    private static final int MAX_SCORE = 750;

    private final ReservationMapper reservationMapper;

    public ReservationService(ReservationMapper reservationMapper) {
        this.reservationMapper = reservationMapper;
    }

    public void insert(Reservation reservation) {
        normalizeAndValidate(reservation);

        Reservation existing = reservationMapper.findByPhone(reservation.getPhone());
        if (existing != null && !Objects.equals(existing.getId(), reservation.getId())) {
            throw new IllegalArgumentException("该手机号已有预约记录");
        }

        reservationMapper.insert(reservation);
    }

    public Reservation findByPhone(String phone) {
        String normalizedPhone = normalizePhone(phone);
        return reservationMapper.findByPhone(normalizedPhone);
    }

    private void normalizeAndValidate(Reservation reservation) {
        if (reservation == null) {
            throw new IllegalArgumentException("预约信息不能为空");
        }

        reservation.setName(requireText(reservation.getName(), "考生姓名"));
        reservation.setGender(requireText(reservation.getGender(), "考生性别"));
        reservation.setPhone(normalizePhone(reservation.getPhone()));
        reservation.setProvince(requireText(reservation.getProvince(), "考生所在省份"));

        if (reservation.getCommunicationTime() == null) {
            throw new IllegalArgumentException("预约沟通时间不能为空");
        }
        if (reservation.getEstimatedScore() == null) {
            throw new IllegalArgumentException("考生预估分数不能为空");
        }
        if (reservation.getEstimatedScore() < MIN_SCORE || reservation.getEstimatedScore() > MAX_SCORE) {
            throw new IllegalArgumentException("考生预估分数必须在0到750之间");
        }
    }

    private String normalizePhone(String phone) {
        String normalizedPhone = requireText(phone, "考生手机号");
        if (!PHONE_PATTERN.matcher(normalizedPhone).matches()) {
            throw new IllegalArgumentException("考生手机号格式不正确");
        }
        return normalizedPhone;
    }

    private String requireText(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalArgumentException(fieldName + "不能为空");
        }
        return value.trim();
    }
}
