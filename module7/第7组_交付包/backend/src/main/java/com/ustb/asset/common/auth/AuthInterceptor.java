package com.ustb.asset.common.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ustb.asset.common.result.Result;
import edu.campus.authclient.CampusUserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录拦截器
 * <p>
 * 从请求头 {@code X-Token} 读取会话。
 * 未登录返回 401；登录信息写入 {@link LoginContext}，请求结束清理。
 * <p>
 * 放行白名单：
 * <ul>
 *   <li>/api/auth/login   登录接口本身</li>
 *   <li>/api/auth/health  健康检查</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final AuthService authService;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) throws Exception {
        // 放行预检请求
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        if ("/api/auth/change-password".equals(request.getRequestURI())
                || "/api/auth/logout".equals(request.getRequestURI())) {
            reject(response, 403, "请在统一认证入口管理登录状态");
            return false;
        }
        LoginUserInfo user = authService.resolveCampusEmployee(CampusUserContext.get().userId());

        if (user == null) {
            reject(response, 403, "当前统一账号未关联在职的资产系统人员");
            return false;
        }

        LoginContext.set(user);
        return true;
    }

    private void reject(HttpServletResponse response, int status, String message) throws Exception {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(Result.fail(status, message)));
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        LoginContext.clear();
    }
}
