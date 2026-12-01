package com.group13.postgraduate.common.auth;

import java.io.IOException;
import java.util.List;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.common.auth.account.AccountRecord;
import com.group13.postgraduate.common.auth.account.AccountStore;
import edu.campus.authclient.CampusUser;
import edu.campus.authclient.CampusUserContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.dao.DataAccessException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** 每次请求重载服务端授权，停用账号、撤销权限/管理范围后旧会话不能保留权限。 */
public class AccountSessionRefreshFilter extends OncePerRequestFilter {
    private final AccountStore accounts;
    private final ObjectMapper mapper;
    private final boolean campusMode;

    public AccountSessionRefreshFilter(AccountStore accounts, ObjectMapper mapper, boolean campusMode) {
        this.accounts = accounts;
        this.mapper = mapper;
        this.campusMode = campusMode;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (campusMode) {
            if (authenticateCampus(response)) {
                chain.doFilter(request, response);
            }
            return;
        }
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (accounts.available() && auth != null && auth.getPrincipal() instanceof CurrentUser user) {
            try {
                var account = accounts.findByUserId(user.userId()).orElse(null);
                if (account == null || !account.enabled()) {
                    var session = request.getSession(false);
                    if (session != null) session.invalidate();
                    SecurityContextHolder.clearContext();
                    error(response, 401, "UNAUTHENTICATED", "登录状态已失效，请重新登录");
                    return;
                }
                authenticateRequest(account.user());
            } catch (DataAccessException error) {
                error(response, 503, "ACCOUNT_STORE_UNAVAILABLE", "账号服务暂时不可用，请稍后重试");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private boolean authenticateCampus(HttpServletResponse response) throws IOException {
        var campusUser = CampusUserContext.getOrNull();
        if (campusUser == null) {
            return true;
        }
        try {
            if (!accounts.available()) {
                error(response, 503, "ACCOUNT_STORE_UNAVAILABLE", "研究生账号服务暂时不可用");
                return false;
            }
            var account = accounts.findByUsername(campusUser.userId()).orElse(null);
            if (account == null || !account.enabled() || !matchesCampusIdentity(account, campusUser)) {
                error(response, 403, "FORBIDDEN", "当前统一账号未关联匹配的研究生管理身份");
                return false;
            }
            authenticateRequest(account.user());
            return true;
        } catch (DataAccessException failure) {
            error(response, 503, "ACCOUNT_STORE_UNAVAILABLE", "研究生账号服务暂时不可用");
            return false;
        }
    }

    private static boolean matchesCampusIdentity(AccountRecord account, CampusUser campusUser) {
        String roleCode = switch (account.user().role()) {
            case STUDENT -> "STUDENT";
            case TEACHER -> "TEACHER";
            case ADMIN -> "M13_ADMIN";
        };
        String businessId = campusUser.businessId();
        // The central directory uses STAFF for employees; this module holds their specific role.
        boolean roleMatches = roleCode.equals(campusUser.role())
                || ("STAFF".equals(campusUser.role()) && !"STUDENT".equals(roleCode));
        return account.username().equals(campusUser.userId()) && roleMatches
                && (businessId == null || businessId.isBlank() || businessId.equals(account.user().businessId()));
    }

    private static void authenticateRequest(CurrentUser user) {
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
        SecurityContextHolder.setContext(context);
    }

    private void error(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        mapper.writeValue(response.getWriter(), ApiResponse.error(code, message));
    }
}
