package com.group13.postgraduate.common.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;

/** 第13组云业务库；与本地登录账号数据源分开，默认不启用。 */
@Configuration
@Profile("cloud-mysql")
public class CloudDatabaseConfiguration {
    @Bean(destroyMethod = "close")
    HikariDataSource businessDataSource(@Value("${CLOUD_DB_URL}") String url,
            @Value("${CLOUD_DB_USER}") String username,
            @Value("${CLOUD_DB_PASSWORD}") String password) {
        var config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);
        config.setMaximumPoolSize(3);
        config.setMinimumIdle(0);
        config.setConnectionTimeout(5000);
        config.setPoolName("business-pool");
        return new HikariDataSource(config);
    }

    @Bean
    JdbcTemplate businessJdbcTemplate(@Qualifier("businessDataSource") DataSource source) {
        return new JdbcTemplate(source);
    }
}
