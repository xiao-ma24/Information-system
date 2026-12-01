package com.campus.club.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.campus.club.auth.AuthInterceptor;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;
    private final boolean standalone;

    public WebConfig(AuthInterceptor authInterceptor, Environment environment) {
        this.authInterceptor = authInterceptor;
        this.standalone = environment.acceptsProfiles(Profiles.of("standalone"));
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        var registration = registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/health");
        if (standalone) {
            registration.excludePathPatterns(
                    "/api/auth/select", "/api/demo/reset", "/api/activity-plaza/images/**");
        }
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (!standalone) {
            return;
        }
        registry.addMapping("/api/**")
                .allowedOriginPatterns("http://localhost:*", "http://127.0.0.1:*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true);
    }
}
