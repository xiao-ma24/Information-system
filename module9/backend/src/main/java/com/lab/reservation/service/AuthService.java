package com.lab.reservation.service;

import com.lab.reservation.dto.AuthDTO;
import com.lab.reservation.vo.LoginVO;
import com.lab.reservation.vo.UserVO;

import java.util.Map;

public interface AuthService {

    LoginVO login(AuthDTO.LoginRequest request);

    void register(AuthDTO.RegisterRequest request);

    Map<String, String> refreshToken(String refreshToken);

    UserVO getCurrentUser(Long userId);

    void logout(Long userId);
}
