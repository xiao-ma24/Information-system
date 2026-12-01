package com.campus.clinic.web;

import com.campus.clinic.common.ApiException;
import com.campus.clinic.service.CampusClinicIdentity;
import edu.campus.authclient.CampusAuthConfiguration;
import edu.campus.authclient.CampusAuthProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@Profile("campus")
@Import(CampusAuthConfiguration.class)
public class CampusClinicConfig implements WebMvcConfigurer {
    private static final Set<String> READ_METHODS = Set.of("GET", "HEAD", "OPTIONS");
    private final CampusClinicIdentity identity;

    public CampusClinicConfig(CampusAuthProperties properties, CampusClinicIdentity identity) {
        if (properties.getInternalSecret().isBlank()) {
            throw new IllegalStateException("统一登录模式需要设置 AUTH_INTERNAL_SECRET");
        }
        this.identity = identity;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                response.setHeader("Cache-Control", "no-store");
                identity.account();
                if (!READ_METHODS.contains(request.getMethod()) && !"1".equals(request.getHeader("X-M12-Request"))) {
                    throw ApiException.forbidden("请从校园门户提交校医院操作");
                }
                return true;
            }
        }).addPathPatterns("/api/**").excludePathPatterns("/api/health");
    }
}
