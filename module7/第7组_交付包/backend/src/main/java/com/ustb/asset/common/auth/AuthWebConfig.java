package com.ustb.asset.common.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 认证配置：注册登录拦截器与管理权限拦截器
 * <p>
 * 拦截器执行顺序（按注册顺序）：
 * <ol>
 *   <li>{@link AuthInterceptor} —— 校验登录态，写入 LoginContext</li>
 *   <li>{@link ManagerAuthInterceptor} —— 校验管理权限，非管理员访问管理接口返回 403</li>
 * </ol>
 * <p>
 * 顺序不能反：管理拦截器要从 LoginContext 读用户信息，
 * 必须等登录拦截器先把用户写进去。
 * <p>
 * 注意：周转住房模块自带的 WebConfig 已移除拦截器，统一由本配置管理。
 */
@Configuration
@RequiredArgsConstructor
public class AuthWebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;
    private final ManagerAuthInterceptor managerAuthInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 1. 登录校验
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/auth/login",
                        "/api/auth/health"
                )
                .order(1);

        // 2. 管理权限校验（依赖上一步写入的 LoginContext）
        registry.addInterceptor(managerAuthInterceptor)
                .addPathPatterns("/api/**")
                .order(2);
    }
}