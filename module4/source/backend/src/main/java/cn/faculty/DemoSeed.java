package cn.faculty;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@org.springframework.core.annotation.Order(0)
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
    name = "faculty.seed-enabled", havingValue = "true", matchIfMissing = true)
class DemoSeed implements ApplicationRunner {
    private final Core db;
    private final Identity identity;
    private final PasswordEncoder passwords;
    private final String password;

    DemoSeed(Core db, Identity identity, PasswordEncoder passwords, @Value("${faculty.demo-password}") String password) {
        this.db = db;
        this.identity = identity;
        this.passwords = passwords;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        if (db.count("SELECT COUNT(*) FROM t_user") > 0) {
            if (!password.isBlank() && db.count("SELECT COUNT(*) FROM t_user_scope WHERE role_code='COLLEG' AND org_scope='020000' AND valid_to IS NULL") == 0) {
                person(db.employeeId(db.today()), "程嘉", "020000", "02", null, "COLLEG", "TREE", "020000");
            }
            return;
        }
        if (password.length() < 14 || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Set FACULTY_DEMO_PASSWORD to a private initial password with 14–72 ASCII characters");
        }
        person("E202600001", "林知行", "000000", "02", null, "HR", "ALL", null);
        person("E202600002", "沈禾", "010000", "02", null, "COLLEG", "TREE", "010000");
        person("E202600003", "许明川", "000000", "02", null, "LEAD", "ALL", null);
        person("E202600004", "周予安", "010100", "01", "02", null, null, null);
        person("E202600005", "罗宁", "010100", "02", null, null, null, null);
        person("E202600006", "何闻", "010100", "04", "03", null, null, null);
        person("E202600007", "秦岚", "010100", "01", "02", null, null, null);
        person("E202600008", "程默", "020000", "01", "01", null, null, null);
        person("E202600009", "容禾", "010100", "02", null, "DEPT", "ORG", "010100");
        person("E202600010", "程嘉", "020000", "02", null, "COLLEG", "TREE", "020000");
        db.sql.update("UPDATE t_employee SET salary=9650.50 WHERE emp_id='E202600004'");
        db.sql.update("UPDATE t_code_seq SET last_seq=GREATEST(last_seq,10) WHERE prefix='E' AND period='ALL'");
        db.sql.update("""
            INSERT INTO t_exchange(message_id,direction,source_system,biz_type,biz_id,source_period,digest,status,receipt,actor_id)
            VALUES ('DEMO-SEED-SALARY','IN','DEMO_FIN','SALARY','E202600004','2026-10',?,'ACCEPTED',
                '{"status":"ACCEPTED","demo":true}', 'E202600001')
            """, identity.lookup("DEMO-SEED-SALARY"));
    }

    private void person(String id, String name, String org, String post, String teacher,
                        String role, String mode, String scope) {
        String demoIdentity = "DEMO-" + id;
        db.sql.update("""
            INSERT INTO t_employee(emp_id,emp_name,id_card,org_id,post_type,work_date,emp_status,teacher_type,id_lookup,edu_level,birth_date)
            VALUES (?,?,?,?,?,'2019-09-01','01',?,?,'硕士','1992-06-01')
            """, id, name, identity.seal(demoIdentity), org, post, teacher, identity.lookup(demoIdentity));
        db.sql.update("""
            INSERT INTO t_user(user_id,login_name,pwd_hash,role_code,user_status) VALUES (?,?,?,?,'00')
            """, id, id, passwords.encode(password), role == null ? "EMP" : role);
        db.sql.update("INSERT INTO t_user_scope(user_id,role_code,scope_mode) VALUES (?,'SELF','SELF')", id);
        if (role != null) db.sql.update("""
            INSERT INTO t_user_scope(user_id,role_code,scope_mode,org_scope) VALUES (?,?,?,?)
            """, id, role, mode, scope);
    }
}

