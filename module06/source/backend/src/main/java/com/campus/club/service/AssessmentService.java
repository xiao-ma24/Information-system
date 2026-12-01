package com.campus.club.service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campus.club.auth.UserService;
import com.campus.club.common.BusinessException;
import com.campus.club.common.CurrentUser;
import com.campus.club.common.JdbcRows;

@Service
public class AssessmentService {

    private static final Pattern TERM_PATTERN =
            Pattern.compile("^(\\d{4})-(\\d{4})\\s*学年第([一二])学期$");

    private static final Map<String, Double> FORMULA_WEIGHTS = new LinkedHashMap<>();

    static {
        FORMULA_WEIGHTS.put("activity_quantity", 15.0);
        FORMULA_WEIGHTS.put("member_scale", 10.0);
        FORMULA_WEIGHTS.put("attendance", 15.0);
        FORMULA_WEIGHTS.put("activity_reputation", 20.0);
        FORMULA_WEIGHTS.put("member_participation", 20.0);
        FORMULA_WEIGHTS.put("admin_review", 20.0);
    }

    private final JdbcTemplate jdbc;
    private final ClubService clubService;
    private final UserService userService;

    public AssessmentService(
            JdbcTemplate jdbc,
            ClubService clubService,
            UserService userService) {
        this.jdbc = jdbc;
        this.clubService = clubService;
        this.userService = userService;
    }

    public List<Map<String, Object>> list() {
        requireAdmin("仅团委管理员可查看社团考核");
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : jdbc.query(assessmentSql() + """
                ORDER BY a.assess_status DESC, a.academic_year DESC
                """, JdbcRows::map)) {
            enrichReviewer(row);
            result.add(decorate(row));
        }
        return result;
    }

    @Transactional
    public Map<String, Object> review(
            long assessId,
            double adminScore,
            String opinion) {
        CurrentUser.User reviewer = CurrentUser.get();
        if (reviewer.roleCode() != 3) {
            throw new BusinessException(403, "仅团委管理员可审定考核");
        }
        if (adminScore < 1 || adminScore > 5) {
            throw new BusinessException("团委评分必须在1到5分之间");
        }
        Map<String, Object> assessment = findAssessment(assessId);
        if (((Number) assessment.get("assess_status")).intValue() == 1) {
            throw new BusinessException("该考核记录已经审定");
        }
        long clubId = ((Number) assessment.get("club_id")).longValue();
        String academicYear = String.valueOf(assessment.get("academic_year"));
        AssessmentMetrics metrics = loadLiveMetrics(clubId, academicYear);
        ComponentScores components = componentScores(metrics, adminScore);
        double finalScore = weightedScore(components);
        String grade = gradeForScore(finalScore);
        String normalizedOpinion =
                opinion == null || opinion.isBlank() ? "考核结果已审定" : opinion.trim();

        jdbc.update("""
                UPDATE club_assessment
                SET activity_num = ?,
                    member_num = ?,
                    attend_rate = ?,
                    participating_member_count = ?,
                    participation_rate = ?,
                    activity_rating = ?,
                    rating_count = ?,
                    admin_score = ?,
                    formula_version = 'V1',
                    final_score = ?,
                    assess_grade = ?,
                    assess_status = 1,
                    reviewer_id = ?
                WHERE assess_id = ?
                """,
                metrics.activityCount(),
                metrics.memberCount(),
                metrics.attendanceRate(),
                metrics.participatingMemberCount(),
                metrics.participationRate(),
                metrics.activityRating(),
                metrics.ratingCount(),
                adminScore,
                finalScore,
                grade,
                reviewer.studentId(),
                assessId);
        jdbc.update("""
                UPDATE audit_record
                SET audit_result = 1, audit_opinion = ?, auditor_id = ?, audit_time = ?
                WHERE biz_type = 3 AND biz_id = ? AND audit_result = 0
                """, normalizedOpinion, reviewer.studentId(),
                Timestamp.valueOf(LocalDateTime.now()), assessId);

        boolean forcedCancelled = enforceLowScoreRule(clubId, reviewer);
        Map<String, Object> result = decorate(findAssessment(assessId));
        result.put("forced_cancelled", forcedCancelled);
        return result;
    }

    private Map<String, Object> decorate(Map<String, Object> raw) {
        Map<String, Object> row = new LinkedHashMap<>(raw);
        long clubId = ((Number) row.get("club_id")).longValue();
        String academicYear = String.valueOf(row.get("academic_year"));
        int status = ((Number) row.get("assess_status")).intValue();
        if (status == 0) {
            AssessmentMetrics live = loadLiveMetrics(clubId, academicYear);
            row.put("activity_num", live.activityCount());
            row.put("member_num", live.memberCount());
            row.put("attend_rate", live.attendanceRate());
            row.put("participating_member_count", live.participatingMemberCount());
            row.put("participation_rate", live.participationRate());
            row.put("activity_rating", live.activityRating());
            row.put("rating_count", live.ratingCount());
        }

        AssessmentMetrics metrics = metricsFromRow(row);
        double adminScore = row.get("admin_score") == null
                ? 0.0
                : ((Number) row.get("admin_score")).doubleValue();
        ComponentScores components = componentScores(metrics, adminScore);
        row.put("component_scores", components.toMap());
        row.put("formula_weights", FORMULA_WEIGHTS);
        row.put("formula_version", row.getOrDefault("formula_version", "V1"));
        if (status == 1 && !"LEGACY".equals(row.get("formula_version"))) {
            row.put("calculated_score", weightedScore(components));
        }
        row.put("club", clubService.get(clubId));
        return row;
    }

    private AssessmentMetrics loadLiveMetrics(long clubId, String academicYear) {
        TermBounds bounds = termBounds(academicYear);
        Timestamp start = Timestamp.valueOf(bounds.start());
        Timestamp end = Timestamp.valueOf(bounds.end());
        int activityCount = count("""
                SELECT COUNT(*) FROM activity
                WHERE club_id = ? AND status IN (1, 3)
                  AND start_time >= ? AND start_time < ?
                """, clubId, start, end);
        int memberCount = count("""
                SELECT COUNT(*) FROM club_member
                WHERE club_id = ? AND join_status = 1
                """, clubId);
        int participatingMemberCount = count("""
                SELECT COUNT(DISTINCT r.student_id)
                FROM registration r
                JOIN activity a ON a.activity_id = r.activity_id
                JOIN club_member m
                  ON m.club_id = a.club_id
                 AND m.student_id = r.student_id
                 AND m.join_status = 1
                WHERE a.club_id = ? AND a.status = 3
                  AND a.start_time >= ? AND a.start_time < ?
                  AND r.reg_status = 1
                """, clubId, start, end);
        int signed = count("""
                SELECT COUNT(*) FROM registration r
                JOIN activity a ON a.activity_id = r.activity_id
                WHERE a.club_id = ? AND a.status = 3
                  AND a.start_time >= ? AND a.start_time < ?
                  AND r.reg_status = 1
                """, clubId, start, end);
        int registered = count("""
                SELECT COUNT(*) FROM registration r
                JOIN activity a ON a.activity_id = r.activity_id
                WHERE a.club_id = ? AND a.status = 3
                  AND a.start_time >= ? AND a.start_time < ?
                  AND r.reg_status <> 2
                """, clubId, start, end);
        Map<String, Object> ratings = jdbc.query("""
                SELECT COUNT(*) AS rating_count,
                       ROUND(AVG(rating.score), 2) AS activity_rating
                FROM sports_activity_rating rating
                JOIN activity a ON a.activity_id = rating.activity_id
                WHERE a.club_id = ? AND a.status = 3
                  AND a.start_time >= ? AND a.start_time < ?
                """, JdbcRows::map, clubId, start, end).get(0);
        int ratingCount = ((Number) ratings.get("rating_count")).intValue();
        Double activityRating = ratings.get("activity_rating") == null
                ? null
                : ((Number) ratings.get("activity_rating")).doubleValue();
        double attendanceRate = registered == 0 ? 0 : round2(100.0 * signed / registered);
        double participationRate = memberCount == 0
                ? 0
                : round2(100.0 * participatingMemberCount / memberCount);
        return new AssessmentMetrics(
                activityCount,
                memberCount,
                participatingMemberCount,
                attendanceRate,
                participationRate,
                activityRating,
                ratingCount);
    }

    private ComponentScores componentScores(
            AssessmentMetrics metrics,
            double adminScore) {
        double activityQuantity = normalizeTarget(metrics.activityCount(), 2);
        double memberScale = normalizeTarget(metrics.memberCount(), 20);
        double attendance = clamp(metrics.attendanceRate());
        double activityReputation = metrics.ratingCount() > 0
                && metrics.activityRating() != null
                ? clamp(metrics.activityRating() / 5.0 * 100.0)
                : 70.0;
        double memberParticipation = clamp(metrics.participationRate());
        double adminReview = adminScore <= 0 ? 0 : clamp(adminScore / 5.0 * 100.0);
        return new ComponentScores(
                activityQuantity,
                memberScale,
                attendance,
                activityReputation,
                memberParticipation,
                adminReview);
    }

    private double weightedScore(ComponentScores scores) {
        return round1(
                scores.activityQuantity() * FORMULA_WEIGHTS.get("activity_quantity") / 100
                + scores.memberScale() * FORMULA_WEIGHTS.get("member_scale") / 100
                + scores.attendance() * FORMULA_WEIGHTS.get("attendance") / 100
                + scores.activityReputation() * FORMULA_WEIGHTS.get("activity_reputation") / 100
                + scores.memberParticipation() * FORMULA_WEIGHTS.get("member_participation") / 100
                + scores.adminReview() * FORMULA_WEIGHTS.get("admin_review") / 100);
    }

    private AssessmentMetrics metricsFromRow(Map<String, Object> row) {
        return new AssessmentMetrics(
                number(row.get("activity_num")).intValue(),
                number(row.get("member_num")).intValue(),
                number(row.get("participating_member_count")).intValue(),
                number(row.get("attend_rate")).doubleValue(),
                number(row.get("participation_rate")).doubleValue(),
                row.get("activity_rating") == null
                        ? null
                        : number(row.get("activity_rating")).doubleValue(),
                number(row.get("rating_count")).intValue());
    }

    private Map<String, Object> findAssessment(long assessId) {
        List<Map<String, Object>> rows = jdbc.query(
                assessmentSql() + " WHERE a.assess_id = ?",
                JdbcRows::map,
                assessId);
        if (rows.isEmpty()) {
            throw new BusinessException(404, "考核记录不存在");
        }
        enrichReviewer(rows.get(0));
        return rows.get(0);
    }

    private String assessmentSql() {
        return """
                SELECT a.assess_id, a.club_id, a.academic_year, a.activity_num,
                       a.member_num, a.attend_rate,
                       a.participating_member_count, a.participation_rate,
                       a.activity_rating, a.rating_count, a.admin_score,
                       a.formula_version, a.hour_sum, a.self_score, a.final_score,
                       a.assess_grade, a.assess_status, a.reviewer_id,
                       (SELECT audit.audit_opinion
                        FROM audit_record audit
                        WHERE audit.biz_type = 3 AND audit.biz_id = a.assess_id
                        ORDER BY audit.audit_id DESC LIMIT 1) AS review_opinion
                FROM club_assessment a
                """;
    }

    private void enrichReviewer(Map<String, Object> row) {
        Object reviewerId = row.get("reviewer_id");
        row.put("reviewer_name",
                reviewerId == null ? null : userService.displayName(String.valueOf(reviewerId)));
    }

    private TermBounds termBounds(String academicYear) {
        Matcher matcher = TERM_PATTERN.matcher(academicYear.trim());
        if (!matcher.matches()) {
            return new TermBounds(
                    LocalDateTime.of(2000, 1, 1, 0, 0),
                    LocalDateTime.of(2100, 1, 1, 0, 0));
        }
        int firstYear = Integer.parseInt(matcher.group(1));
        int secondYear = Integer.parseInt(matcher.group(2));
        if ("一".equals(matcher.group(3))) {
            return new TermBounds(
                    LocalDateTime.of(firstYear, 9, 1, 0, 0),
                    LocalDateTime.of(secondYear, 2, 1, 0, 0));
        }
        return new TermBounds(
                LocalDateTime.of(secondYear, 2, 1, 0, 0),
                LocalDateTime.of(secondYear, 9, 1, 0, 0));
    }

    private String gradeForScore(double score) {
        if (score >= 90) {
            return "优秀";
        }
        if (score >= 80) {
            return "合格";
        }
        if (score >= 60) {
            return "基本合格";
        }
        return "不合格";
    }

    private boolean enforceLowScoreRule(long clubId, CurrentUser.User reviewer) {
        List<Map<String, Object>> latest = jdbc.query("""
                SELECT final_score
                FROM club_assessment
                WHERE club_id = ? AND assess_status = 1 AND final_score IS NOT NULL
                ORDER BY academic_year DESC
                LIMIT 2
                """, JdbcRows::map, clubId);
        boolean twoConsecutiveFailures = latest.size() == 2
                && latest.stream().allMatch(
                        item -> ((Number) item.get("final_score")).doubleValue() < 60);
        if (!twoConsecutiveFailures) {
            return false;
        }
        String status = clubService.clubStatus(clubId);
        if ("cancelled".equals(status) || "cancelling".equals(status)) {
            return false;
        }
        jdbc.update("UPDATE club SET status = 2 WHERE club_id = ?", clubId);
        jdbc.update("""
                UPDATE club_member SET join_status = 2
                WHERE club_id = ? AND join_status IN (0, 1)
                """, clubId);
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        jdbc.update("""
                INSERT INTO audit_record
                (biz_type, biz_id, submitter_id, auditor_id, audit_result,
                 audit_opinion, submit_time, audit_time)
                VALUES (2, ?, ?, ?, 1, ?, ?, ?)
                """,
                clubId,
                reviewer.studentId(),
                reviewer.studentId(),
                "连续两个学期考核低于60分，系统强制注销社团。",
                now,
                now);
        return true;
    }

    private void requireAdmin(String message) {
        if (CurrentUser.get().roleCode() != 3) {
            throw new BusinessException(403, message);
        }
    }

    private int count(String sql, Object... arguments) {
        Integer value = jdbc.queryForObject(sql, Integer.class, arguments);
        return value == null ? 0 : value;
    }

    private Number number(Object value) {
        return value == null ? 0 : (Number) value;
    }

    private double normalizeTarget(int value, int target) {
        return clamp(100.0 * value / target);
    }

    private double clamp(double value) {
        return Math.max(0, Math.min(100, value));
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private record TermBounds(LocalDateTime start, LocalDateTime end) {
    }

    private record AssessmentMetrics(
            int activityCount,
            int memberCount,
            int participatingMemberCount,
            double attendanceRate,
            double participationRate,
            Double activityRating,
            int ratingCount) {
    }

    private record ComponentScores(
            double activityQuantity,
            double memberScale,
            double attendance,
            double activityReputation,
            double memberParticipation,
            double adminReview) {

        Map<String, Object> toMap() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("activity_quantity", activityQuantity);
            result.put("member_scale", memberScale);
            result.put("attendance", attendance);
            result.put("activity_reputation", activityReputation);
            result.put("member_participation", memberParticipation);
            result.put("admin_review", adminReview);
            return result;
        }
    }
}
