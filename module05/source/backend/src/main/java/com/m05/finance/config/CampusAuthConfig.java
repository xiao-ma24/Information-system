package com.m05.finance.config;

import com.m05.finance.auth.AuthSupport;
import com.m05.finance.common.ApiException;
import edu.campus.authclient.CampusAuthConfiguration;
import edu.campus.authclient.CampusAuthProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Set;

@Configuration
@Profile("campus")
@Import(CampusAuthConfiguration.class)
public class CampusAuthConfig implements WebMvcConfigurer {
    private static final Set<String> READ_METHODS = Set.of("GET", "HEAD", "OPTIONS");
    private final AuthSupport auth;

    public CampusAuthConfig(CampusAuthProperties properties, AuthSupport auth) {
        if (properties.getInternalSecret().isBlank()) {
            throw new IllegalStateException("统一登录模式需要设置 AUTH_INTERNAL_SECRET");
        }
        this.auth = auth;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                response.setHeader("Cache-Control", "no-store");
                auth.require();
                // The same-origin client can set this header, while cross-site forms cannot.
                if (!READ_METHODS.contains(request.getMethod()) && !"1".equals(request.getHeader("X-M05-Request"))) {
                    throw ApiException.forbidden("请从校园门户提交财务操作");
                }
                return true;
            }
        }).addPathPatterns("/api/**").excludePathPatterns("/api/health");
    }
}
