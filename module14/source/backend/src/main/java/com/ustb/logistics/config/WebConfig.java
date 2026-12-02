package com.ustb.logistics.config;

import com.ustb.logistics.module.auth.AccessService;
import com.ustb.logistics.module.auth.CurrentUserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final CurrentUserService currentUserService;
    private final boolean standalone;
    private final String uploadDir;

    public WebConfig(CurrentUserService currentUserService, Environment environment,
                     @Value("${app.upload-dir}") String uploadDir) {
        this.currentUserService = currentUserService;
        this.standalone = environment.acceptsProfiles(Profiles.of("standalone"));
        this.uploadDir = uploadDir;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (!standalone) {
            return;
        }
        // 附件预览与原来的静态附件一样通过同源入口访问。
        registry.addMapping("/api/files/content").allowedOrigins();
        registry.addMapping("/api/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }

    /**
     * 新附件写入 /uploads/，已有记录也可能通过 /files/ 引用同一存储目录。
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = Path.of(uploadDir).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/uploads/**", "/files/**")
                .addResourceLocations(location.endsWith("/") ? location : location + "/");
    }

    /**
     * 模块级角色准入。
     * 动作级（谁能审批、谁能完成某张工单）在具体 Controller 里判断。
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 申领：仅后勤内部人员（学生、教职工不可进入）
        registry.addInterceptor(new RoleInterceptor(
                        AccessService.INTERNAL, currentUserService, "物资申领模块"))
                .addPathPatterns("/api/requisitions/**");

        // 排班：仅后勤内部人员；具体看本部门还是全校由 Controller 按角色过滤
        registry.addInterceptor(new RoleInterceptor(
                        AccessService.INTERNAL, currentUserService, "人员排班模块"))
                .addPathPatterns("/api/schedules/**");

        // 工单状态变更：学生/教职工不能操作
        registry.addInterceptor(new RoleInterceptor(
                        AccessService.INTERNAL, currentUserService, "工单状态变更"))
                .addPathPatterns("/api/repair-orders/*/status");
    }
}
