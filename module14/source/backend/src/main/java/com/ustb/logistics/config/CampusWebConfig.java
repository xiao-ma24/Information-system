package com.ustb.logistics.config;

import com.ustb.logistics.module.auth.CurrentUserService;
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

@Configuration
@Profile("!standalone")
@Import(CampusAuthConfiguration.class)
public class CampusWebConfig implements WebMvcConfigurer {
    private final CurrentUserService currentUsers;

    public CampusWebConfig(CurrentUserService currentUsers, CampusAuthProperties auth) {
        if (auth.getInternalSecret().isBlank()) {
            throw new IllegalStateException("统一登录模式需要设置 AUTH_INTERNAL_SECRET");
        }
        this.currentUsers = currentUsers;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                currentUsers.current();
                return true;
            }
        }).addPathPatterns("/api/**", "/uploads/**", "/files/**").order(-1);
    }
}
