package com.group13.postgraduate;

import com.group13.postgraduate.common.auth.*;
import com.group13.postgraduate.common.auth.account.*;
import com.zaxxer.hikari.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;

class JdbcAccountStoreTest {
    @Test void accountLookupReleasesItsConnectionBeforeLoadingPermissionsAndScopes() {
        var config=new HikariConfig();
        config.setJdbcUrl("jdbc:h2:mem:single-account-connection;MODE=MySQL");
        config.setUsername("sa"); config.setPassword("");
        config.setMaximumPoolSize(1); config.setConnectionTimeout(300);
        try (var source=new HikariDataSource(config)) {
            new ResourceDatabasePopulator(new FileSystemResource("database/auth/001-account-schema.sql")).execute(source);
            new LocalAccountSeeder(source,new BCryptPasswordEncoder(),"admin123").run(new DefaultApplicationArguments());
            var store=new JdbcAccountStore(new JdbcTemplate(source));
            var account=store.findByUsername("admin").orElseThrow();
            assertEquals(Role.ADMIN,account.user().role());
            assertTrue(account.user().permissions().contains(Permission.ASSESSMENT_CONFIRM));
            assertTrue(account.user().managementScopes().contains(new ManagementScope(BusinessModule.M1,"SEM","2024")));
            assertEquals(account,store.findByUserId("local-admin").orElseThrow());
            assertTrue(store.findByUsername("missing").isEmpty());
        }
    }
}
