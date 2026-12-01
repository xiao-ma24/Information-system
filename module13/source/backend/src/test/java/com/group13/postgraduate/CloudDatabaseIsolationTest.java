package com.group13.postgraduate;

import javax.sql.DataSource;
import com.group13.postgraduate.common.auth.account.AccountDatabaseConfiguration;
import com.group13.postgraduate.common.auth.account.AccountStore;
import com.group13.postgraduate.common.auth.account.LocalAccountSeeder;
import com.group13.postgraduate.common.database.CloudDatabaseConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.assertj.core.api.Assertions.assertThat;

class CloudDatabaseIsolationTest {
    @Test
    void localAccountsAndSeederNeverUseTheCloudBusinessDataSource() {
        new ApplicationContextRunner()
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("auth-mysql", "cloud-mysql"))
                .withPropertyValues("DB_URL=jdbc:h2:mem:isolated-local-auth;MODE=MySQL", "DB_USERNAME=sa", "DB_PASSWORD=",
                        "CLOUD_DB_URL=jdbc:h2:mem:isolated-cloud-business;MODE=MySQL", "CLOUD_DB_USER=sa", "CLOUD_DB_PASSWORD=",
                        "scaffold.auth.seed=true", "AUTH_TEST_PASSWORD=Only-for-isolated-tests-2026")
                .withBean(PasswordEncoder.class, BCryptPasswordEncoder::new)
                .withUserConfiguration(AccountDatabaseConfiguration.class, CloudDatabaseConfiguration.class, LocalAccountSeeder.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    var accounts = context.getBean("accountDataSource", DataSource.class);
                    var business = context.getBean("businessDataSource", DataSource.class);
                    assertThat(business).isNotSameAs(accounts);
                    assertThat(context.getBean("businessJdbcTemplate", JdbcTemplate.class).getDataSource()).isSameAs(business);
                    new ResourceDatabasePopulator(new FileSystemResource("database/auth/001-account-schema.sql")).execute(accounts);
                    context.getBean(LocalAccountSeeder.class).run(new DefaultApplicationArguments());
                    assertThat(context.getBean(AccountStore.class).findByUsername("student-a")).isPresent();
                    assertThat(new JdbcTemplate(accounts).queryForObject("SELECT COUNT(*) FROM scaffold_auth_account", Integer.class)).isEqualTo(5);
                    assertThat(new JdbcTemplate(business).queryForObject(
                            "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'PUBLIC'", Integer.class)).isZero();
                });
    }
}
