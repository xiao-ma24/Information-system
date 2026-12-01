package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.dto.AuthDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.security.JwtUtil;
import com.lab.reservation.service.AuthService;
import com.lab.reservation.util.ConvertUtil;
import com.lab.reservation.vo.LoginVO;
import com.lab.reservation.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final Set<String> ALLOWED_REGISTER_ROLES = Set.of("student", "teacher");

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Override
    public LoginVO login(AuthDTO.LoginRequest request) {
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, request.getUsername()));

        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.USER_LOGIN_FAILED);
        }

        if ("pending".equals(user.getStatus())) {
            throw new BusinessException(ErrorCode.USER_PENDING_APPROVAL);
        }

        if (!"active".equals(user.getStatus())) {
            throw new BusinessException(ErrorCode.USER_DISABLED);
        }

        String accessToken = jwtUtil.generateAccessToken(user.getId(), user.getUsername(), user.getRole());
        String refreshToken = jwtUtil.generateRefreshToken(user.getId(), user.getUsername());

        LoginVO vo = new LoginVO();
        vo.setAccessToken(accessToken);
        vo.setRefreshToken(refreshToken);
        vo.setUser(ConvertUtil.toUserVO(user));
        return vo;
    }

    @Override
    public void register(AuthDTO.RegisterRequest request) {
        Long count = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUsername, request.getUsername()));
        if (count > 0) {
            throw new BusinessException(ErrorCode.USERNAME_EXISTS);
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRealName(request.getRealName());
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        String role = request.getRole() != null ? request.getRole().toLowerCase() : "student";
        if (!ALLOWED_REGISTER_ROLES.contains(role)) {
            role = "student";
        }
        user.setRole(role);
        user.setDepartment(request.getDepartment());
        user.setStudentId(request.getStudentId());
        if ("student".equals(role)) {
            Integer g = request.getGrade();
            user.setGrade(g != null && g >= 1 && g <= 6 ? g : 1);
            user.setBookingPermission(user.getGrade() >= 3);
        }
        user.setCreditScore(100);
        user.setStatus("pending");
        userMapper.insert(user);
    }

    @Override
    public Map<String, String> refreshToken(String refreshToken) {
        if (!jwtUtil.validateToken(refreshToken)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        String type = jwtUtil.parseToken(refreshToken).get("type", String.class);
        if (!"refresh".equals(type)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        Long userId = jwtUtil.getUserIdFromToken(refreshToken);
        User user = userMapper.selectById(userId);
        if (user == null || !"active".equals(user.getStatus())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        String newAccessToken = jwtUtil.generateAccessToken(user.getId(), user.getUsername(), user.getRole());
        Map<String, String> result = new HashMap<>();
        result.put("accessToken", newAccessToken);
        return result;
    }

    @Override
    public UserVO getCurrentUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        UserVO vo = ConvertUtil.toUserVO(user);
        List<String> permissions;
        switch (user.getRole()) {
            case "admin":
                permissions = Arrays.asList("user:manage", "lab:manage", "equipment:manage", "reservation:review", "rule:manage", "credit:manage");
                break;
            case "teacher":
                permissions = Arrays.asList("reservation:create", "reservation:view", "equipment:view", "lab:view");
                break;
            default:
                permissions = Arrays.asList("reservation:create", "reservation:view", "equipment:view", "lab:view");
                break;
        }
        vo.setPermissions(permissions);
        return vo;
    }

    @Override
    public void logout(Long userId) {
        // Stateless JWT: no server-side action needed
    }
}
