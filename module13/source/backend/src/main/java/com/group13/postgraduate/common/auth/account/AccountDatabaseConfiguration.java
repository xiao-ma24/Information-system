package com.group13.postgraduate.common.auth.account;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
@Profile("auth-mysql")
public class AccountDatabaseConfiguration {
    @Bean(destroyMethod = "close")
    HikariDataSource accountDataSource(@Value("${DB_URL}") String url,
            @Value("${DB_USERNAME}") String username, @Value("${DB_PASSWORD}") String password) {
        var config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);
        config.setMaximumPoolSize(3);
        config.setConnectionTimeout(5000);
        config.setPoolName("account-pool");
        return new HikariDataSource(config);
    }

    @Bean
    JdbcAccountStore accountStore(@Qualifier("accountDataSource") DataSource accountDataSource) {
        return new JdbcAccountStore(new JdbcTemplate(accountDataSource));
    }
}
