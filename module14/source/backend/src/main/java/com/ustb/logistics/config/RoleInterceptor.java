package com.ustb.logistics.config;

import com.ustb.logistics.common.BizException;
import com.ustb.logistics.module.auth.CurrentUser;
import com.ustb.logistics.module.auth.CurrentUserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Set;

/**
 * 通用角色拦截器：按接口路径前缀限制可访问的角色。
 *
 * 这里只做「模块级」粗粒度控制（能不能进这个模块），
 * 「动作级」控制（能不能审批、能不能完成某张单）在各 Controller/Service 里做。
 */
public class RoleInterceptor implements HandlerInterceptor {

    private final Set<String> allowedRoles;
    private final CurrentUserService currentUserService;
    private final String moduleName;

    public RoleInterceptor(Set<String> allowedRoles, CurrentUserService currentUserService, String moduleName) {
        this.allowedRoles = allowedRoles;
        this.currentUserService = currentUserService;
        this.moduleName = moduleName;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        CurrentUser user = currentUserService.current();
        if (!allowedRoles.contains(user.role())) {
            throw new BizException(403,
                    "角色「%s」不能使用%s".formatted(user.role(), moduleName));
        }
        return true;
    }
}
