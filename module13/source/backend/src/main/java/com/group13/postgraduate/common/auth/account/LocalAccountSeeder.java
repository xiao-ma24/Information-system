package com.group13.postgraduate.common.auth.account;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** 显式开启后，只向已审阅并建好的空账号表写入虚构数据；不会执行建表或覆盖现有账号。 */
@Component
@Profile("auth-mysql")
@ConditionalOnProperty(name = "scaffold.auth.seed", havingValue = "true")
public class LocalAccountSeeder implements ApplicationRunner {
    private final DataSource source;
    private final PasswordEncoder passwords;
    private final String password;
    public LocalAccountSeeder(@Qualifier("accountDataSource") DataSource source, PasswordEncoder passwords,
            @Value("${AUTH_TEST_PASSWORD:admin123}") String password) {
        this.source = source; this.passwords = passwords; this.password = password;
    }

    public void run(ApplicationArguments arguments) {
        if (password.length() < 6 || password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new IllegalStateException("课堂账号密码至少6个字符且不超过72个UTF-8字节");
        var jdbc = new JdbcTemplate(source);
        new TransactionTemplate(new DataSourceTransactionManager(source)).executeWithoutResult(status -> {
            for (String table : new String[]{"scaffold_auth_account", "scaffold_auth_permission", "scaffold_auth_scope", "scaffold_auth_guidance"})
                if (jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class) != 0)
                    throw new IllegalStateException("初始化仅允许空账号表；已有数据时拒绝写入");
            add(jdbc, "student-a", "STUDENT", "M202441093", "小明同学", "010-5550-1001");
            add(jdbc, "student-b", "STUDENT", "M202441094", "小红同学", "010-5550-1002");
            add(jdbc, "teacher-a", "TEACHER", "E202600001", "李华老师", "010-5550-2001");
            add(jdbc, "teacher-b", "TEACHER", "E202600003", "王芳老师", "010-5550-2002");
            add(jdbc, "admin", "ADMIN", "E202600002", "贾怡管理员", "010-5550-3001");
            jdbc.update("INSERT INTO scaffold_auth_guidance (teacher_id, student_id, active) VALUES (?, ?, TRUE)",
                    "E202600001", "M202441093");
            jdbc.update("INSERT INTO scaffold_auth_guidance (teacher_id, student_id, active) VALUES (?, ?, TRUE)",
                    "E202600003", "M202441094");
        });
    }

    private void add(JdbcTemplate jdbc, String name, String role, String business, String display, String phone) {
        String id = "local-" + name;
        jdbc.update("""
                INSERT INTO scaffold_auth_account
                (user_id, username, password_hash, enabled, role, business_id, display_name, department, major, phone, data_source)
                VALUES (?, ?, ?, TRUE, ?, ?, ?, ?, ?, ?, 'LOCAL_TEST')
                """, id, name, passwords.encode(password), role, business, display,
                role.equals("ADMIN") ? "研究生院" : "经济管理学院",
                role.equals("ADMIN") ? "高等教育管理" : "管理科学与工程", phone);
        jdbc.update("INSERT INTO scaffold_auth_permission (user_id, permission) VALUES (?, ?)", id, "PROGRESS_READ");
        jdbc.update("INSERT INTO scaffold_auth_permission (user_id, permission) VALUES (?, ?)", id,
                role.equals("ADMIN") ? "PROGRESS_CHECK" : role.equals("STUDENT") ? "PROGRESS_CORRECT" : "PROGRESS_GUIDE");
        jdbc.update("INSERT INTO scaffold_auth_permission (user_id, permission) VALUES (?, ?)", id, "TRAINING_PLAN_READ");
        if (role.equals("ADMIN"))
            for (String permission : new String[]{"TRAINING_PLAN_WRITE", "TRAINING_PLAN_CONFIRM", "TRAINING_SCHEME_MANAGE"})
                jdbc.update("INSERT INTO scaffold_auth_permission (user_id, permission) VALUES (?, ?)", id, permission);
        if (role.equals("TEACHER"))
            jdbc.update("INSERT INTO scaffold_auth_permission (user_id, permission) VALUES (?, ?)", id, "TRAINING_PLAN_REVIEW");
        jdbc.update("INSERT INTO scaffold_auth_permission (user_id, permission) VALUES (?, ?)", id, "ACADEMIC_ACTIVITY_READ");
        jdbc.update("INSERT INTO scaffold_auth_permission (user_id, permission) VALUES (?, ?)", id, "PRACTICE_READ");
        jdbc.update("INSERT INTO scaffold_auth_permission (user_id, permission) VALUES (?, ?)", id,
                role.equals("STUDENT") ? "PRACTICE_WRITE" : role.equals("TEACHER") ? "PRACTICE_REVIEW" : "PRACTICE_CONFIRM");
        jdbc.update("INSERT INTO scaffold_auth_permission (user_id, permission) VALUES (?, ?)", id, "ASSESSMENT_READ");
        jdbc.update("INSERT INTO scaffold_auth_permission (user_id, permission) VALUES (?, ?)", id,
                role.equals("STUDENT") ? "ASSESSMENT_WRITE" : role.equals("TEACHER") ? "ASSESSMENT_REVIEW" : "ASSESSMENT_CONFIRM");
        if (role.equals("TEACHER"))
            jdbc.update("INSERT INTO scaffold_auth_permission (user_id, permission) VALUES (?, ?)", id, "ACADEMIC_ACTIVITY_REVIEW");
        if (role.equals("ADMIN"))
            jdbc.update("INSERT INTO scaffold_auth_permission (user_id, permission) VALUES (?, ?)", id, "ACADEMIC_ACTIVITY_CONFIRM");
        if (role.equals("STUDENT")) {
            jdbc.update("UPDATE scaffold_auth_account SET unit_id = 'SEM', batch_id = '2024' WHERE user_id = ?", id);
            jdbc.update("INSERT INTO scaffold_auth_permission (user_id, permission) VALUES (?, ?)", id, "ACADEMIC_ACTIVITY_WRITE");
        }
        if (role.equals("ADMIN"))
            jdbc.update("INSERT INTO scaffold_auth_permission (user_id, permission) VALUES (?, ?)", id, "TRAINING_PLAN_PREVIEW");
        if (role.equals("ADMIN"))
            for (String managedModule : new String[]{"M1", "M2", "M3", "M4"})
                jdbc.update("INSERT INTO scaffold_auth_scope (user_id, module, unit_id, batch_id) VALUES (?, ?, 'SEM', '2024')",
                        id, managedModule);
    }
}
