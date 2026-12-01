package com.campus.club.service;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campus.club.auth.UserService;
import com.campus.club.common.BusinessException;
import com.campus.club.common.CurrentUser;
import com.campus.club.common.JdbcRows;
@Service
public class ClubService {

    public static final String PROFILE_PREFIX = "[社团资料变更]";
    public static final String APPLICATION_PREFIX = "社团申请：";

    private final JdbcTemplate jdbc;
    private final UserService userService;
    private final ActivityRatingService activityRatingService;

    public ClubService(
            JdbcTemplate jdbc,
            UserService userService,
            ActivityRatingService activityRatingService) {
        this.jdbc = jdbc;
        this.userService = userService;
        this.activityRatingService = activityRatingService;
    }

    public List<Map<String, Object>> list(String keyword, String category, String status) {
        CurrentUser.User viewer = CurrentUser.get();
        String normalizedKeyword = keyword == null ? "" : keyword.trim().toLowerCase();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : baseClubs()) {
            Map<String, Object> club = decorate(row);
            String derivedStatus = String.valueOf(club.get("status"));
            if ("cancelled".equals(derivedStatus)) {
                continue;
            }
            boolean visible = viewer.roleCode() == 3
                    || "active".equals(derivedStatus)
                    || Objects.equals(club.get("leader_id"), viewer.studentId());
            if (!visible) {
                continue;
            }
            if (status != null && !status.isBlank() && !status.equals(derivedStatus)) {
                continue;
            }
            if (category != null && !category.isBlank()
                    && !category.equals(String.valueOf(club.get("category")))) {
                continue;
            }
            String searchable = (club.get("club_name") + " " + club.get("category") + " "
                    + club.get("intro")).toLowerCase();
            if (!normalizedKeyword.isEmpty() && !searchable.contains(normalizedKeyword)) {
                continue;
            }
            result.add(club);
        }
        result.sort((left, right) -> Long.compare(
                ((Number) right.get("club_id")).longValue(),
                ((Number) left.get("club_id")).longValue()));
        return result;
    }

    public Map<String, Object> get(long clubId) {
        return decorate(findBaseClub(clubId));
    }

    @Transactional
    public Map<String, Object> register(Map<String, Object> body) {
        CurrentUser.User user = CurrentUser.get();
        if (user.roleCode() == 3) {
            throw new BusinessException(403, "团委管理员不能申请成立社团");
        }
        String clubName = JdbcRows.text(body, "club_name", true);
        Integer existing = jdbc.queryForObject(
                "SELECT COUNT(*) FROM club WHERE club_name = ?",
                Integer.class, clubName);
        if (existing != null && existing > 0) {
            throw new BusinessException("全校已有同名社团");
        }
        String foundedDate = JdbcRows.text(body, "founded_date", false);
        validateApplicationDate(foundedDate);
        long clubId = insertAndReturnId("""
                INSERT INTO club (club_name, category, intro, leader_id, founded_date, status)
                VALUES (?, ?, ?, ?, ?, 0)
                """,
                clubName,
                JdbcRows.text(body, "category", true),
                JdbcRows.text(body, "intro", false),
                user.studentId(),
                nullableDate(foundedDate));

        jdbc.update("""
                INSERT INTO club_member (club_id, student_id, club_role, join_status)
                VALUES (?, ?, 2, 0)
                """, clubId, user.studentId());

        jdbc.update("""
                INSERT INTO audit_record
                (biz_type, biz_id, submitter_id, auditor_id, audit_result, audit_opinion, submit_time, audit_time)
                VALUES (1, ?, ?, ?, 0, ?, ?, NULL)
                """,
                clubId,
                user.studentId(),
                userService.firstAdminId(),
                "申请成立社团",
                Timestamp.valueOf(LocalDateTime.now()));
        return get(clubId);
    }

    @Transactional
    public Map<String, Object> update(long clubId, Map<String, Object> body) {
        CurrentUser.User user = CurrentUser.get();
        Map<String, Object> club = findBaseClub(clubId);
        requireLeader(club, user);
        if ("cancelling".equals(String.valueOf(decorate(club).get("status")))) {
            throw new BusinessException("社团注销审核期间不能修改资料");
        }
        if (pendingProfileChange(clubId) != null) {
            throw new BusinessException("已有一项资料变更正在审核中");
        }
        String nextName = JdbcRows.text(body, "club_name", true);
        Integer duplicate = jdbc.queryForObject("""
                SELECT COUNT(*) FROM club WHERE club_name = ? AND club_id <> ?
                """, Integer.class, nextName, clubId);
        if (duplicate != null && duplicate > 0) {
            throw new BusinessException("全校已有同名社团");
        }

        String category = JdbcRows.text(body, "category", true);
        String intro = JdbcRows.text(body, "intro", false);
        String foundedDate = JdbcRows.text(body, "founded_date", false);
        jdbc.update("""
                UPDATE club SET club_name = ?, category = ?, intro = ?, founded_date = ?
                WHERE club_id = ?
                """, nextName, category, intro, nullableDate(foundedDate), clubId);
        jdbc.update("""
                INSERT INTO audit_record
                (biz_type, biz_id, submitter_id, auditor_id, audit_result, audit_opinion, submit_time, audit_time)
                VALUES (1, ?, ?, ?, 0, ?, ?, NULL)
                """,
                clubId,
                user.studentId(),
                userService.firstAdminId(),
                PROFILE_PREFIX,
                Timestamp.valueOf(LocalDateTime.now()));
        return get(clubId);
    }

    @Transactional
    public Map<String, Object> cancel(long clubId, Map<String, Object> body) {
        CurrentUser.User user = CurrentUser.get();
        Map<String, Object> club = findBaseClub(clubId);
        requireLeader(club, user);
        if (!"active".equals(String.valueOf(decorate(club).get("status")))) {
            throw new BusinessException("当前社团状态不允许申请注销");
        }
        jdbc.update("UPDATE club SET status = 2 WHERE club_id = ?", clubId);
        jdbc.update("""
                INSERT INTO audit_record
                (biz_type, biz_id, submitter_id, auditor_id, audit_result, audit_opinion, submit_time, audit_time)
                VALUES (2, ?, ?, ?, 0, ?, ?, NULL)
                """,
                clubId,
                user.studentId(),
                userService.firstAdminId(),
                JdbcRows.text(body, "reason", false),
                Timestamp.valueOf(LocalDateTime.now()));
        return get(clubId);
    }

    public List<Map<String, Object>> members(long clubId, Integer joinStatus) {
        Map<String, Object> club = findBaseClub(clubId);
        CurrentUser.User user = CurrentUser.get();
        if (user.roleCode() != 3 && !Objects.equals(club.get("leader_id"), user.studentId())) {
            throw new BusinessException(403, "无权查看该社团成员");
        }
        String sql = """
                SELECT m.member_id, m.club_id, m.student_id, m.club_role, m.join_status,
                       m.application_reason, m.applicant_hobbies,
                       m.relevant_experience, m.apply_time,
                       m.review_time, m.review_opinion
                FROM club_member m
                WHERE m.club_id = ?
                """;
        Object[] arguments;
        if (joinStatus == null) {
            arguments = new Object[] { clubId };
        } else {
            sql += " AND m.join_status = ?";
            arguments = new Object[] { clubId, joinStatus };
        }
        sql += " ORDER BY m.member_id";
        List<Map<String, Object>> rows = jdbc.query(sql, JdbcRows::map, arguments);
        rows.forEach(row -> userService.enrich(
                row, "student_id", "student_name", "college_name", "phone"));
        return rows;
    }

    @Transactional
    public Map<String, Object> reviewMember(
            long clubId,
            long memberId,
            int joinStatus,
            String reviewOpinion) {
        Map<String, Object> club = findBaseClub(clubId);
        requireLeader(club, CurrentUser.get());
        if (joinStatus != 1 && joinStatus != 2) {
            throw new BusinessException("成员审核状态只能是1或2");
        }
        int updated = jdbc.update("""
                UPDATE club_member
                SET join_status = ?, review_time = ?, review_opinion = ?
                WHERE member_id = ? AND club_id = ?
                """, joinStatus, Timestamp.valueOf(LocalDateTime.now()),
                reviewOpinion == null ? "" : reviewOpinion.trim(),
                memberId, clubId);
        if (updated == 0) {
            throw new BusinessException(404, "成员申请不存在");
        }
        Map<String, Object> member = jdbc.queryForObject("""
                SELECT m.member_id, m.club_id, m.student_id, m.club_role, m.join_status,
                       m.application_reason, m.applicant_hobbies,
                       m.relevant_experience, m.apply_time,
                       m.review_time, m.review_opinion
                FROM club_member m
                WHERE m.member_id = ?
                """, JdbcRows::map, memberId);
        userService.enrich(member, "student_id", "student_name", "college_name", "phone");
        return member;
    }

    @Transactional
    public Map<String, Object> join(long clubId, Map<String, Object> body) {
        CurrentUser.User user = CurrentUser.get();
        Map<String, Object> club = findBaseClub(clubId);
        if (!"active".equals(decorate(club).get("status"))) {
            throw new BusinessException("该社团当前不可申请加入");
        }
        String applicationReason =
                JdbcRows.text(body, "application_reason", true);
        String applicantHobbies =
                JdbcRows.text(body, "applicant_hobbies", true);
        String relevantExperience =
                JdbcRows.text(body, "relevant_experience", false);
        List<Map<String, Object>> rows = jdbc.query("""
                SELECT member_id, join_status FROM club_member
                WHERE club_id = ? AND student_id = ?
                """, JdbcRows::map, clubId, user.studentId());
        if (rows.isEmpty()) {
            jdbc.update("""
                    INSERT INTO club_member
                    (club_id, student_id, club_role, join_status,
                     application_reason, applicant_hobbies, relevant_experience, apply_time)
                    VALUES (?, ?, 1, 0, ?, ?, ?, ?)
                    """, clubId, user.studentId(), applicationReason,
                    applicantHobbies, relevantExperience,
                    Timestamp.valueOf(LocalDateTime.now()));
        } else {
            int status = ((Number) rows.get(0).get("join_status")).intValue();
            if (status == 1) {
                throw new BusinessException("你已加入该社团");
            }
            if (status == 0) {
                throw new BusinessException("你的入社申请正在处理中");
            }
            jdbc.update("""
                    UPDATE club_member
                    SET join_status = 0,
                        application_reason = ?,
                        applicant_hobbies = ?,
                        relevant_experience = ?,
                        apply_time = ?,
                        review_time = NULL,
                        review_opinion = NULL
                    WHERE member_id = ?
                    """, applicationReason, applicantHobbies,
                    relevantExperience, Timestamp.valueOf(LocalDateTime.now()),
                    rows.get(0).get("member_id"));
        }
        return Map.of("success", true);
    }

    @Transactional
    public Map<String, Object> exit(long clubId) {
        CurrentUser.User user = CurrentUser.get();
        Map<String, Object> club = findBaseClub(clubId);
        if (Objects.equals(club.get("leader_id"), user.studentId())) {
            throw new BusinessException("负责人不能直接退出自己管理的社团");
        }
        int updated = jdbc.update("""
                UPDATE club_member SET join_status = 2
                WHERE club_id = ? AND student_id = ? AND join_status IN (0, 1)
                """, clubId, user.studentId());
        if (updated == 0) {
            throw new BusinessException(404, "没有可退出的社团关系");
        }
        return Map.of("success", true);
    }

    public List<Map<String, Object>> myMemberships() {
        String studentId = CurrentUser.get().studentId();
        List<Map<String, Object>> result = jdbc.query("""
                SELECT m.member_id, m.club_id, m.student_id, m.club_role, m.join_status,
                       c.club_name, c.category, c.intro, c.leader_id, c.founded_date
                FROM club_member m
                JOIN club c ON c.club_id = m.club_id
                WHERE m.student_id = ?
                ORDER BY m.member_id DESC
                """, JdbcRows::map, studentId);
        for (Map<String, Object> membership : result) {
            membership.put("club_status", clubStatus(((Number) membership.get("club_id")).longValue()));
            membership.put("leader_name",
                    userService.displayName(String.valueOf(membership.get("leader_id"))));
        }
        return result;
    }

    public List<Map<String, Object>> assessments(long clubId) {
        Map<String, Object> club = findBaseClub(clubId);
        CurrentUser.User user = CurrentUser.get();
        if (user.roleCode() != 3
                && !Objects.equals(club.get("leader_id"), user.studentId())) {
            throw new BusinessException(403, "仅该社团负责学生可查看考核记录");
        }
        List<Map<String, Object>> rows = jdbc.query("""
                SELECT a.assess_id, a.club_id, a.academic_year,
                       a.activity_num, a.member_num, a.attend_rate,
                       a.participating_member_count,
                       a.participation_rate, a.activity_rating, a.rating_count,
                       a.admin_score, a.formula_version, a.hour_sum, a.self_score,
                       a.final_score, a.assess_grade,
                       a.assess_status, a.reviewer_id,
                       (SELECT audit.audit_opinion
                        FROM audit_record audit
                        WHERE audit.biz_type = 3 AND audit.biz_id = a.assess_id
                        ORDER BY audit.audit_id DESC LIMIT 1) AS review_opinion
                FROM club_assessment a
                WHERE a.club_id = ?
                ORDER BY a.academic_year DESC
                """, JdbcRows::map, clubId);
        for (Map<String, Object> row : rows) {
            Object reviewerId = row.get("reviewer_id");
            row.put("reviewer_name",
                    reviewerId == null ? null : userService.displayName(String.valueOf(reviewerId)));
        }
        return rows;
    }

    public List<Map<String, Object>> completedActivities(long clubId) {
        Map<String, Object> club = findBaseClub(clubId);
        CurrentUser.User user = CurrentUser.get();
        if (user.roleCode() != 3
                && !Objects.equals(club.get("leader_id"), user.studentId())) {
            throw new BusinessException(403, "仅该社团负责学生可查看已完成活动");
        }
        List<Map<String, Object>> rows = jdbc.query("""
                SELECT a.activity_id, a.title, a.content, a.start_time, a.end_time,
                       a.location, a.capacity, a.summary,
                       (SELECT COUNT(*) FROM registration r
                        WHERE r.activity_id = a.activity_id
                          AND r.reg_status <> 2) AS registered_count,
                       (SELECT COUNT(*) FROM registration r
                        WHERE r.activity_id = a.activity_id
                          AND r.reg_status = 1) AS signed_count,
                       (SELECT ROUND(AVG(rating.score), 1)
                        FROM sports_activity_rating rating
                        WHERE rating.activity_id = a.activity_id) AS rating_average,
                       (SELECT COUNT(*) FROM sports_activity_rating rating
                        WHERE rating.activity_id = a.activity_id) AS rating_count
                FROM activity a
                WHERE a.club_id = ? AND a.status = 3
                ORDER BY a.end_time DESC, a.activity_id DESC
                """, JdbcRows::map, clubId);
        for (Map<String, Object> row : rows) {
            int registered = ((Number) row.get("registered_count")).intValue();
            int signed = ((Number) row.get("signed_count")).intValue();
            row.put("attendance_rate",
                    registered == 0 ? 0.0 : Math.round(1000.0 * signed / registered) / 10.0);
        }
        return rows;
    }

    public List<Map<String, Object>> myApplications() {
        String studentId = CurrentUser.get().studentId();
        List<Map<String, Object>> rows = jdbc.query("""
                SELECT audit_id, biz_type, biz_id, submitter_id, auditor_id,
                       audit_result, audit_opinion, submit_time, audit_time
                FROM audit_record
                WHERE biz_type = 1
                  AND submitter_id = ?
                  AND audit_opinion NOT LIKE ?
                ORDER BY submit_time DESC, audit_id DESC
                """, JdbcRows::map, studentId, PROFILE_PREFIX + "%");
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> audit : rows) {
            long clubId = ((Number) audit.get("biz_id")).longValue();
            Map<String, Object> application = new LinkedHashMap<>();
            application.put("audit_id", audit.get("audit_id"));
            application.put("club_id", clubId);
            application.put("audit_result", audit.get("audit_result"));
            application.put("submit_time", audit.get("submit_time"));
            application.put("audit_time", audit.get("audit_time"));
            application.put("leader_id", studentId);
            application.put("leader_name", CurrentUser.get().studentName());
            application.put("college_name", CurrentUser.get().collegeName());
            application.put("member_count", 0);
            application.put("is_manager", true);

            List<Map<String, Object>> clubs = jdbc.query("""
                    SELECT club_name, category, founded_date FROM club WHERE club_id = ?
                    """, JdbcRows::map, clubId);
            if (!clubs.isEmpty()) {
                application.putAll(clubs.get(0));
                application.put("status", clubStatus(clubId));
                application.put("review_opinion", audit.get("audit_opinion"));
            } else {
                Map<String, String> metadata =
                        parseApplicationOpinion(String.valueOf(audit.get("audit_opinion")));
                application.put("club_name", metadata.getOrDefault("club_name", "已清理的社团申请"));
                application.put("category", metadata.getOrDefault("category", "社团申请"));
                application.put("founded_date", null);
                application.put("status", "rejected");
                application.put("review_opinion", metadata.getOrDefault("review_opinion", ""));
            }
            result.add(application);
        }
        return result;
    }

    public String applicationReviewOpinion(Map<String, Object> club, String reviewOpinion) {
        String base = APPLICATION_PREFIX
                + club.get("club_name")
                + "；类别："
                + club.get("category")
                + "；审核意见：";
        int remaining = Math.max(0, 255 - base.length());
        String review = reviewOpinion == null ? "" : reviewOpinion.trim();
        if (review.length() > remaining) {
            review = review.substring(0, remaining);
        }
        return base + review;
    }

    public Map<String, String> parseApplicationOpinion(String opinion) {
        Map<String, String> result = new LinkedHashMap<>();
        if (opinion == null || !opinion.startsWith(APPLICATION_PREFIX)) {
            return result;
        }
        String value = opinion.substring(APPLICATION_PREFIX.length());
        int categoryIndex = value.indexOf("；类别：");
        int reviewIndex = value.indexOf("；审核意见：");
        if (categoryIndex >= 0 && reviewIndex > categoryIndex) {
            result.put("club_name", value.substring(0, categoryIndex));
            result.put(
                    "category",
                    value.substring(categoryIndex + "；类别：".length(), reviewIndex));
            result.put(
                    "review_opinion",
                    value.substring(reviewIndex + "；审核意见：".length()));
        }
        return result;
    }

    public Map<String, Object> findBaseClub(long clubId) {
        List<Map<String, Object>> rows = jdbc.query("""
                SELECT c.club_id, c.club_name, c.category, c.intro, c.leader_id, c.founded_date
                FROM club c
                WHERE c.club_id = ?
                """, JdbcRows::map, clubId);
        if (rows.isEmpty()) {
            throw new BusinessException(404, "社团不存在");
        }
        Map<String, Object> club = rows.get(0);
        enrichLeader(club);
        return club;
    }

    public Map<String, Object> decorate(Map<String, Object> club) {
        CurrentUser.User user = CurrentUser.get();
        long clubId = ((Number) club.get("club_id")).longValue();
        Map<String, Object> result = new LinkedHashMap<>(club);
        result.put("status", clubStatus(clubId));
        result.put("member_count", count("""
                SELECT COUNT(*) FROM club_member WHERE club_id = ? AND join_status = 1
                """, clubId));
        result.put("pending_member_count", count("""
                SELECT COUNT(*) FROM club_member WHERE club_id = ? AND join_status = 0
                """, clubId));
        result.put("is_manager", Objects.equals(club.get("leader_id"), user.studentId()));
        result.put("membership_status", jdbc.queryForList("""
                SELECT join_status FROM club_member WHERE club_id = ? AND student_id = ?
                ORDER BY member_id DESC LIMIT 1
                """, Integer.class, clubId, user.studentId()).stream().findFirst().orElse(null));
        result.put("pending_change", pendingProfileChange(clubId));
        result.put("leader_hobbies", jdbc.queryForList("""
                SELECT tag_code FROM user_hobby_tag
                WHERE user_id = ?
                ORDER BY sort_no, tag_code
                """, String.class, club.get("leader_id")));
        result.putAll(activityRatingService.clubRating(clubId));
        return result;
    }

    public Map<String, Object> pendingProfileChange(long clubId) {
        List<Map<String, Object>> rows = jdbc.query("""
                SELECT audit_id, audit_opinion, submit_time
                FROM audit_record
                WHERE biz_type = 1 AND biz_id = ? AND audit_result = 0
                  AND audit_opinion LIKE ?
                ORDER BY audit_id DESC LIMIT 1
                """, JdbcRows::map, clubId, PROFILE_PREFIX + "%");
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        String opinion = String.valueOf(row.get("audit_opinion"));
        Map<String, Object> club = findBaseClub(clubId);
        Map<String, Object> requested = new LinkedHashMap<>();
        requested.put("club_name", club.get("club_name"));
        requested.put("category", club.get("category"));
        requested.put("intro", club.get("intro"));
        requested.put("founded_date", club.get("founded_date"));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("audit_id", row.get("audit_id"));
        result.put("submit_time", row.get("submit_time"));
        result.put("requested", requested);
        return result;
    }

    public String clubStatus(long clubId) {
        List<Map<String, Object>> cancellation = jdbc.query("""
                SELECT audit_result FROM audit_record
                WHERE biz_type = 2 AND biz_id = ? ORDER BY audit_id DESC LIMIT 1
                """, JdbcRows::map, clubId);
        if (!cancellation.isEmpty()) {
            int result = ((Number) cancellation.get(0).get("audit_result")).intValue();
            if (result == 0) {
                return "cancelling";
            }
            if (result == 1) {
                return "cancelled";
            }
        }
        List<Map<String, Object>> registration = jdbc.query("""
                SELECT audit_result, audit_opinion FROM audit_record
                WHERE biz_type = 1 AND biz_id = ? AND audit_opinion NOT LIKE ?
                ORDER BY audit_id DESC LIMIT 1
                """, JdbcRows::map, clubId, PROFILE_PREFIX + "%");
        if (!registration.isEmpty()) {
            int result = ((Number) registration.get(0).get("audit_result")).intValue();
            if (result == 0) {
                return "pending";
            }
            if (result == 2) {
                return "rejected";
            }
        }
        return "active";
    }

    public boolean isProfileChange(String opinion) {
        return opinion != null && opinion.startsWith(PROFILE_PREFIX);
    }

    private List<Map<String, Object>> baseClubs() {
        List<Map<String, Object>> rows = jdbc.query("""
                SELECT c.club_id, c.club_name, c.category, c.intro, c.leader_id, c.founded_date
                FROM club c
                ORDER BY c.club_id
                """, JdbcRows::map);
        rows.forEach(this::enrichLeader);
        return rows;
    }

    private void enrichLeader(Map<String, Object> club) {
        String leaderId = String.valueOf(club.get("leader_id"));
        club.put("leader_name", userService.displayName(leaderId));
        club.put("college_name", userService.collegeName(leaderId));
        club.put("leader_phone", userService.phone(leaderId));
    }

    private void requireLeader(Map<String, Object> club, CurrentUser.User user) {
        if (!Objects.equals(club.get("leader_id"), user.studentId())) {
            throw new BusinessException(403, "仅社团负责人可执行该操作");
        }
    }

    private long insertAndReturnId(String sql, Object... arguments) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int index = 0; index < arguments.length; index++) {
                statement.setObject(index + 1, arguments[index]);
            }
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new BusinessException(500, "未能生成社团编号");
        }
        return key.longValue();
    }

    private Object nullableDate(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private void validateApplicationDate(String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        try {
            LocalDate date = LocalDate.parse(value);
            LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
            if (date.isBefore(today)) {
                throw new BusinessException("拟批准日期不能早于今天");
            }
        } catch (DateTimeParseException exception) {
            throw new BusinessException("社团成立日期格式不正确");
        }
    }

    private int count(String sql, Object... arguments) {
        Integer value = jdbc.queryForObject(sql, Integer.class, arguments);
        return value == null ? 0 : value;
    }
}
