package com.group13.postgraduate.common.auth.account;

import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("!auth-mysql")
public class AccountStoreConfiguration {
    @Bean
    AccountStore unavailableAccountStore() {
        return new AccountStore() {
            public Optional<AccountRecord> findByUsername(String name) { return Optional.empty(); }
            public Optional<AccountRecord> findByUserId(String id) { return Optional.empty(); }
            public boolean isActiveSupervisor(String teacher, String student) { return false; }
            public boolean available() { return false; }
        };
    }
}
