package com.m05.finance.auth;

import com.m05.finance.dto.Dtos;
import com.m05.finance.repo.FinanceRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.context.annotation.Profile;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 本地开发实现：从 HttpSession 取当前用户。
 * 集成统一登录时替换本类（例如改为从 DBA 提供的 Cookie/网关注入信息解析），Controller 无需改动。
 */
@Service
@Profile("!campus")
public class SessionCurrentUserService implements CurrentUserService {

    public static final String SESSION_KEY = "M05_CURRENT_USER";

    private final FinanceRepository repository;

    public SessionCurrentUserService(FinanceRepository repository) {
        this.repository = repository;
    }

    @Override
    public CurrentUser current() {
        HttpSession session = session(false);
        if (session == null) {
            return null;
        }
        Object username = session.getAttribute(SESSION_KEY);
        if (username == null) {
            return null;
        }
        Dtos.User user = repository.findUser(String.valueOf(username));
        if (user == null) {
            return null;
        }
        return CurrentUser.from(user);
    }

    private HttpSession session(boolean create) {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return null;
        }
        HttpServletRequest request = attributes.getRequest();
        return request.getSession(create);
    }
}
