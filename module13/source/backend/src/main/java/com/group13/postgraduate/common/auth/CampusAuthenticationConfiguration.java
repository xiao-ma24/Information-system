package com.group13.postgraduate.common.auth;

import edu.campus.authclient.CampusAuthConfiguration;
import edu.campus.authclient.CampusAuthProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("campus")
@Import(CampusAuthConfiguration.class)
public class CampusAuthenticationConfiguration {
    public CampusAuthenticationConfiguration(CampusAuthProperties properties) {
        if (properties.getInternalSecret().isBlank()) {
            throw new IllegalStateException("统一登录模式需要设置 AUTH_INTERNAL_SECRET");
        }
    }
}
