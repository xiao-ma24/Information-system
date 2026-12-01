package com.lab.reservation.util;

import com.lab.reservation.entity.User;
import com.lab.reservation.vo.UserVO;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class ConvertUtil {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static UserVO toUserVO(User user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setEmail(user.getEmail());
        vo.setPhone(user.getPhone());
        vo.setAvatar(user.getAvatar());
        vo.setRole(user.getRole());
        vo.setDepartment(user.getDepartment());
        vo.setStudentId(user.getStudentId());
        vo.setCreditScore(user.getCreditScore());
        vo.setGrade(user.getGrade());
        vo.setBookingPermission(user.getBookingPermission());
        vo.setStatus(user.getStatus());
        vo.setCreatedAt(formatDateTime(user.getCreatedAt()));
        return vo;
    }

    public static String formatDateTime(LocalDateTime dt) {
        return dt != null ? dt.format(FORMATTER) : null;
    }

    private ConvertUtil() {}
}
