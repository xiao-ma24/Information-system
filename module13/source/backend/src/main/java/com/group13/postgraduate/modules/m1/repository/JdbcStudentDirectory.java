package com.group13.postgraduate.modules.m1.repository;

import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;
import com.group13.postgraduate.common.auth.*;
import com.group13.postgraduate.modules.m1.model.entity.StudentReference;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** 课堂身份适配器：只读本地账号库，不在云库复制账号或密码。 */
@Repository
@Profile("auth-mysql & cloud-mysql")
public class JdbcStudentDirectory implements StudentDirectory {
    private final JdbcTemplate jdbc;
    private final GuidanceRelationshipService guidance;
    public JdbcStudentDirectory(@Qualifier("accountDataSource") DataSource source,
            GuidanceRelationshipService guidance) {
        this.jdbc = new JdbcTemplate(source);
        this.guidance = guidance;
    }
    private List<StudentReference> students() {
        return jdbc.query("""
                SELECT business_id, display_name, unit_id, batch_id FROM scaffold_auth_account
                WHERE role = 'STUDENT' AND enabled = TRUE AND unit_id IS NOT NULL AND batch_id IS NOT NULL
                ORDER BY business_id
                """, (rs, n) -> new StudentReference(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)));
    }
    public List<StudentReference> visibleTo(CurrentUser user) {
        return students().stream().filter(s -> switch (user.role()) {
            case STUDENT -> user.businessId().equals(s.studentId());
            case TEACHER -> guidance.isActiveSupervisor(user.businessId(), s.studentId());
            case ADMIN -> user.managementScopes().contains(new ManagementScope(BusinessModule.M1, s.unitId(), s.batchId()));
        }).toList();
    }
    public Optional<StudentReference> find(String studentId) {
        return students().stream().filter(s -> s.studentId().equals(studentId)).findFirst();
    }
}
