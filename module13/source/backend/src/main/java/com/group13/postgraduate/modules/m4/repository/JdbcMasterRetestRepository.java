package com.group13.postgraduate.modules.m4.repository;

import com.group13.postgraduate.common.auth.ManagementScope;
import com.group13.postgraduate.modules.m4.model.dto.MasterRetestRequests;
import com.group13.postgraduate.modules.m4.model.entity.MasterRetestApplication;
import com.group13.postgraduate.modules.m4.model.entity.MasterRetestScore;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
@Profile("auth-mysql & cloud-mysql")
public class JdbcMasterRetestRepository {
    private static final String APPLICATIONS = """
            SELECT a.*, c.training_unit_code, c.major_code, c.major_name,
                (c.catalog_status = 'APPROVED' AND c.admission_year = a.admission_year
                AND EXISTS (
                    SELECT 1
                    FROM annual_admission_reference r
                    JOIN annual_reference_tutor rt ON rt.reference_id = r.reference_id
                    JOIN tutor_qualification t ON t.qualification_id = rt.qualification_id
                    JOIN m4_qualification_scope qs ON qs.qualification_id = t.qualification_id AND qs.batch_code = a.batch_code
                    WHERE r.catalog_entry_id = c.catalog_entry_id AND r.publication_status = 'PUBLISHED'
                      AND t.qualification_status = 'VALID' AND t.admission_year = c.admission_year
                      AND NOT EXISTS (SELECT 1 FROM m4_qualification_scope newer WHERE newer.batch_code = qs.batch_code
                          AND newer.source_qualification_no = qs.source_qualification_no AND newer.revision_no > qs.revision_no)
                      AND t.training_unit_code = c.training_unit_code AND t.major_code = c.major_code
                      AND t.education_level = c.education_level AND t.degree_type = c.degree_type
                      AND t.study_mode = c.study_mode
                      AND (t.research_direction_code = c.research_direction_code
                           OR (t.research_direction_code IS NULL AND c.research_direction_code IS NULL))
                )) AS catalog_ready
            FROM master_retest_application a JOIN admission_catalog_entry c
              ON c.catalog_entry_id = a.catalog_entry_id
            WHERE c.training_unit_code = ? AND a.batch_code = ?
              AND a.selection_category IN ('MASTER_FIRST', 'MASTER_TRANSFER', 'MASTER_EXEMPT')
              AND a.source_system = 'COURSE_MOCK'
            """;

    private static final RowMapper<MasterRetestApplication> APPLICATION_ROW = (r, n) ->
            new MasterRetestApplication(r.getLong("application_id"), r.getString("candidate_id"),
                    r.getString("source_application_no"), r.getInt("admission_year"),
                    r.getString("training_unit_code"), r.getString("batch_code"),
                    r.getString("major_code"), r.getString("major_name"), r.getString("selection_category"),
                    r.getObject("retest_confirmed_at", LocalDateTime.class), r.getBoolean("catalog_ready"),
                    MasterRetestApplication.ReviewStatus.valueOf(r.getString("review_status")),
                    r.getString("reviewer_id"), r.getObject("reviewed_at", LocalDateTime.class),
                    r.getString("review_note"));

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;

    public JdbcMasterRetestRepository(@Qualifier("businessJdbcTemplate") JdbcTemplate jdbc,
            @Qualifier("businessDataSource") DataSource dataSource) {
        this.jdbc = jdbc;
        this.transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    }

    public List<MasterRetestApplication> list(ManagementScope scope) {
        return jdbc.query(APPLICATIONS + " ORDER BY a.application_id", APPLICATION_ROW,
                scope.unitId(), scope.batchId());
    }

    public Optional<MasterRetestApplication> find(ManagementScope scope, long id, boolean lock) {
        return jdbc.query(APPLICATIONS + " AND a.application_id = ?" + (lock ? " FOR UPDATE" : ""),
                APPLICATION_ROW, scope.unitId(), scope.batchId(), id).stream().findFirst();
    }

    public List<MasterRetestScore> scores(long id) {
        return jdbc.query("""
                SELECT score_version, initial_score, initial_score_ref, retest_score,
                    retest_result, verified_by, verified_at, score_record_id
                FROM master_score_record WHERE application_id = ? ORDER BY score_version DESC
                """, (r, n) -> new MasterRetestScore(r.getInt("score_version"), r.getBigDecimal("initial_score"),
                r.getString("initial_score_ref"), r.getBigDecimal("retest_score"),
                MasterRetestScore.RetestResult.valueOf(r.getString("retest_result")),
                r.getString("verified_by"), r.getObject("verified_at", LocalDateTime.class), bonuses(r.getLong("score_record_id"))), id);
    }

    private List<MasterRetestScore.Bonus> bonuses(long scoreId) {
        return jdbc.query("""
                SELECT component_code, score, source_ref FROM master_score_component
                WHERE score_record_id = ? AND component_type = 'POLICY_BONUS' ORDER BY component_code
                """, (r, n) -> new MasterRetestScore.Bonus(r.getString("component_code"),
                r.getBigDecimal("score"), r.getString("source_ref")), scoreId);
    }

    public void review(long id, MasterRetestRequests.Review input, String actor) {
        jdbc.update("""
                UPDATE master_retest_application SET review_status = ?, review_note = ?, reviewer_id = ?,
                    reviewed_at = CURRENT_TIMESTAMP WHERE application_id = ?
                """, input.status().name(), input.note().strip(), actor, id);
        var materialVersion = jdbc.queryForObject("""
                SELECT MAX(version_no) FROM master_retest_material WHERE application_id = ? AND material_code = 'ELIGIBILITY'
                """, Integer.class, id);
        if (materialVersion != null) {
            jdbc.update("""
                    UPDATE master_retest_material SET check_result = ?
                    WHERE application_id = ? AND material_code = 'ELIGIBILITY' AND version_no = ?
                    """, input.status().name(), id, materialVersion);
        }
        jdbc.update("""
                INSERT INTO m4_master_eligibility_history (application_id, review_status, review_note, reviewer_id, reviewed_at)
                VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)
                """, id, input.status().name(), input.note().strip(), actor);
    }

    public void recordScore(long id, int version, MasterRetestRequests.Score input, String actor) {
        jdbc.update("""
                INSERT INTO master_score_record (application_id, score_version, initial_score, initial_score_ref,
                    retest_score, retest_result, verified_by, verified_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                """, id, version, input.initialScore(), normalRef(input.initialScoreRef()), input.retestScore(),
                input.result().name(), actor);
        if (input.reportedBonuses().isEmpty()) return;
        var recordId = jdbc.queryForObject("""
                SELECT score_record_id FROM master_score_record WHERE application_id = ? AND score_version = ?
                """, Long.class, id, version);
        for (var bonus : input.reportedBonuses()) {
            jdbc.update("""
                    INSERT INTO master_score_component (score_record_id, component_type, component_code, score,
                        verification_status, source_ref) VALUES (?, 'POLICY_BONUS', ?, ?, 'VERIFIED', ?)
                    """, recordId, bonus.code(), bonus.score(), bonus.sourceRef().strip());
        }
    }

    public boolean hasReportedMaterial(long id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM master_retest_material WHERE application_id = ?)
                """, Boolean.class, id));
    }

    public static String normalRef(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    public <T> T inTransaction(Supplier<T> action) {
        return transaction.execute(status -> action.get());
    }
}
