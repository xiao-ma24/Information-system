package com.ustb.research.config;

import edu.campus.authclient.CampusAuthConfiguration;
import edu.campus.authclient.CampusAuthProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("!standalone")
@Import(CampusAuthConfiguration.class)
public class CampusAuthSetup {
    public CampusAuthSetup(CampusAuthProperties properties) {
        if (properties.getInternalSecret().isBlank()) {
            throw new IllegalStateException("统一登录模式需要设置 AUTH_INTERNAL_SECRET");
        }
    }
}
