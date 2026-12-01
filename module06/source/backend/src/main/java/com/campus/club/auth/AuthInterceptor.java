package com.campus.club.auth;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.campus.club.common.BusinessException;
import com.campus.club.common.CurrentUser;

import edu.campus.authclient.CampusUserContext;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final UserService userService;
    private final boolean standalone;

    public AuthInterceptor(UserService userService, Environment environment) {
        this.userService = userService;
        this.standalone = environment.acceptsProfiles(Profiles.of("standalone"));
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (!standalone) {
            CurrentUser.set(userService.fromCampus(CampusUserContext.getOrNull()));
            return true;
        }
        String studentId = request.getHeader("X-Student-Id");
        if (studentId == null || studentId.isBlank()) {
            throw new BusinessException(401, "请先选择进入身份");
        }
        CurrentUser.set(userService.findUser(studentId.trim()));
        return true;
    }

    @Override
    public void afterCompletion(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler,
            Exception ex) {
        CurrentUser.clear();
    }
}
