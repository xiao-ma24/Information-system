package com.group13.postgraduate.common.database;

import java.sql.Connection;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** 显式启用的连接自测：仅查询元数据，可选连接级临时表读写，不创建持久业务表。 */
@Component
@Profile("cloud-db-check")
public class CloudDatabaseCheck implements ApplicationRunner {
    private final DataSource source;
    private final boolean writeProbe;
    private final boolean exitAfterCheck;
    private final ConfigurableApplicationContext context;

    public CloudDatabaseCheck(@Qualifier("businessDataSource") DataSource source,
            @Value("${scaffold.cloud.write-probe:false}") boolean writeProbe,
            @Value("${scaffold.cloud.exit-after-check:false}") boolean exitAfterCheck,
            ConfigurableApplicationContext context) {
        this.source = source;
        this.writeProbe = writeProbe;
        this.exitAfterCheck = exitAfterCheck;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        try (var connection = source.getConnection()) {
            var database = scalar(connection, "SELECT DATABASE()");
            if (!"postgraduate_mgmt".equals(database)) {
                throw new IllegalStateException("云库自测仅允许在第13组 postgraduate_mgmt 执行");
            }
            if (!"1".equals(scalar(connection, "SELECT 1"))) {
                throw new IllegalStateException("SELECT 1 检查失败");
            }
            var version = scalar(connection, "SELECT VERSION()");
            var tables = scalar(connection,
                    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE()");
            String cipher;
            try (var statement = connection.createStatement();
                    var result = statement.executeQuery("SHOW SESSION STATUS LIKE 'Ssl_cipher'")) {
                cipher = result.next() ? result.getString(2) : "";
            }
            System.out.printf("CLOUD_DB_CHECK OK database=%s version=%s select1=1 tables=%s tls=%s%n",
                    database, version, tables, cipher == null || cipher.isBlank() ? "OFF" : cipher);
            if (writeProbe) {
                verifyTemporaryCrud(connection);
                System.out.println("CLOUD_DB_TEMP_CRUD OK insert/select/update/delete; persistent_tables_unchanged=true");
            }
        } finally {
            if (exitAfterCheck) context.close();
        }
    }

    private static String scalar(Connection connection, String sql) throws Exception {
        try (var statement = connection.createStatement(); var result = statement.executeQuery(sql)) {
            if (!result.next()) throw new IllegalStateException("云库查询未返回结果");
            return result.getString(1);
        }
    }

    private static void verifyTemporaryCrud(Connection connection) throws Exception {
        // 不使用 IF NOT EXISTS 或持久表；同名临时表已存在时直接失败，不覆盖。
        try (var statement = connection.createStatement()) {
            statement.execute("CREATE TEMPORARY TABLE scaffold_cloud_connection_probe "
                    + "(id INT PRIMARY KEY, note VARCHAR(32) NOT NULL)");
            try {
                if (statement.executeUpdate("INSERT INTO scaffold_cloud_connection_probe VALUES (1, 'created')") != 1
                        || !"created".equals(scalar(connection,
                                "SELECT note FROM scaffold_cloud_connection_probe WHERE id = 1"))
                        || statement.executeUpdate("UPDATE scaffold_cloud_connection_probe SET note = 'updated' WHERE id = 1") != 1
                        || !"updated".equals(scalar(connection,
                                "SELECT note FROM scaffold_cloud_connection_probe WHERE id = 1"))
                        || statement.executeUpdate("DELETE FROM scaffold_cloud_connection_probe WHERE id = 1") != 1
                        || !"0".equals(scalar(connection, "SELECT COUNT(*) FROM scaffold_cloud_connection_probe"))) {
                    throw new IllegalStateException("云库临时表读写检查失败");
                }
            } finally {
                statement.execute("DROP TEMPORARY TABLE scaffold_cloud_connection_probe");
            }
        }
    }
}
