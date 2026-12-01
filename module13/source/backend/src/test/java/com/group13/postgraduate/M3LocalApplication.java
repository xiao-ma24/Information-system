package com.group13.postgraduate;

import com.group13.postgraduate.common.auth.account.LocalAccountSeeder;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.*;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;

import javax.sql.DataSource;

/** 仅测试类路径的本机预览入口；不打包进交付jar，不接受外部数据库。 */
@TestConfiguration
public class M3LocalApplication {
    public static void main(String[] args) {
        var app = new SpringApplication(PostgraduateApplication.class, M3LocalApplication.class);
        app.addInitializers(
                context ->
                        context.getEnvironment()
                                .getPropertySources()
                                .addFirst(
                                        new MapPropertySource(
                                                "m3-local-only",
                                                Map.of(
                                                        "DB_URL",
                                                        "jdbc:h2:mem:m3-local-auth;MODE=MySQL;DB_CLOSE_DELAY=-1",
                                                        "DB_USERNAME",
                                                        "sa",
                                                        "DB_PASSWORD",
                                                        "",
                                                        "CLOUD_DB_URL",
                                                        "jdbc:h2:mem:m3-local-business;MODE=MySQL;DB_CLOSE_DELAY=-1",
                                                        "CLOUD_DB_USER",
                                                        "sa",
                                                        "CLOUD_DB_PASSWORD",
                                                        "",
                                                        "scaffold.auth.demo-switch",
                                                        "true",
                                                        "scaffold.auth.seed",
                                                        "false",
                                                        "server.address",
                                                        "127.0.0.1"))));
        app.setAdditionalProfiles("auth-mysql", "cloud-mysql");
        app.run(args);
    }

    @Bean
    ApplicationRunner m3LocalFixtures(
            @Qualifier("accountDataSource") DataSource accounts,
            @Qualifier("businessDataSource") DataSource business,
            PasswordEncoder passwords) {
        return args -> {
            // 即使环境变量覆盖默认配置，也拒绝向MySQL或其他库执行预览初始化。
            try (var a = accounts.getConnection();
                    var b = business.getConnection()) {
                if (!a.getMetaData().getURL().startsWith("jdbc:h2:mem:m3-local-auth")
                        || !b.getMetaData().getURL().startsWith("jdbc:h2:mem:m3-local-business"))
                    throw new IllegalStateException("本地预览仅允许专属H2内存库");
            }
            new ResourceDatabasePopulator(
                            new FileSystemResource("database/auth/001-account-schema.sql"))
                    .execute(accounts);
            new LocalAccountSeeder(accounts, passwords, "admin123")
                    .run(new DefaultApplicationArguments());
            new ResourceDatabasePopulator(
                            new FileSystemResource("database/m1/005-supervisor-selection.sql"),
                            new FileSystemResource("database/m1/013-supervisor-resume.sql"),
                            new FileSystemResource("database/m3/001-m3-business.sql"),
                            new FileSystemResource("database/m3/002-m3-test-data.sql"))
                    .execute(business);
            System.out.println(
                    "M3_LOCAL_READY: fictional fixtures in isolated H2; no cloud database"
                        + " accessed.");
        };
    }
}
