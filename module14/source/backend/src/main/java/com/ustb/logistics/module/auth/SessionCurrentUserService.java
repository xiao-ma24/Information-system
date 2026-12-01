package com.ustb.logistics.module.auth;

import com.ustb.logistics.common.BizException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** 本地开发时将登录状态保存在 HttpSession。 */
@Service
@Profile("standalone")
public class SessionCurrentUserService implements CurrentUserService {

    static final String SESSION_KEY = "LOGIN_USER";

    @Override
    public CurrentUser current() {
        CurrentUser user = currentOrNull();
        if (user == null) {
            throw new BizException(401, "未登录或登录已过期，请重新登录");
        }
        return user;
    }

    @Override
    public CurrentUser currentOrNull() {
        HttpServletRequest request = currentRequest();
        if (request == null) {
            return null;
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(SESSION_KEY);
        return value instanceof CurrentUser cu ? cu : null;
    }

    /** 登录成功后写入会话 */
    void login(CurrentUser user) {
        HttpServletRequest request = currentRequest();
        if (request == null) {
            throw new BizException(500, "无法获取当前请求上下文");
        }
        request.getSession(true).setAttribute(SESSION_KEY, user);
    }

    /** 退出登录 */
    void logout() {
        HttpServletRequest request = currentRequest();
        if (request != null) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
        }
    }

    private HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return attrs.getRequest();
        }
        return null;
    }
}
