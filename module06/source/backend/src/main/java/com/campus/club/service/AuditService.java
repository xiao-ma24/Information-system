package com.campus.club.service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campus.club.auth.UserService;
import com.campus.club.common.BusinessException;
import com.campus.club.common.CurrentUser;
import com.campus.club.common.JdbcRows;

@Service
public class AuditService {

    private final JdbcTemplate jdbc;
    private final ClubService clubService;
    private final ActivityService activityService;
    private final UserService userService;

    public AuditService(
            JdbcTemplate jdbc,
            ClubService clubService,
            ActivityService activityService,
            UserService userService) {
        this.jdbc = jdbc;
        this.clubService = clubService;
        this.activityService = activityService;
        this.userService = userService;
    }

    public List<Map<String, Object>> list(String bizTypes, Integer auditResult) {
        CurrentUser.User user = CurrentUser.get();
        if (user.roleCode() != 3) {
            throw new BusinessException(403, "仅团委管理员可查看审核中心");
        }
        Set<Integer> requestedTypes = bizTypes == null || bizTypes.isBlank()
                ? Set.of(1, 2, 3, 4, 5, 6)
                : java.util.Arrays.stream(bizTypes.split(","))
                        .map(String::trim)
                        .filter(value -> !value.isEmpty())
                        .map(Integer::valueOf)
                        .collect(Collectors.toSet());
        List<Map<String, Object>> raw = jdbc.query("""
                SELECT a.audit_id, a.biz_type, a.biz_id, a.submitter_id, a.auditor_id,
                       a.audit_result, a.audit_opinion, a.submit_time, a.audit_time
                FROM audit_record a
                ORDER BY a.audit_result, a.submit_time DESC
                """, JdbcRows::map);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> audit : raw) {
            userService.enrich(audit, "submitter_id", "submitter_name", "submitter_college", null);
            Object auditorId = audit.get("auditor_id");
            audit.put("auditor_name",
                    auditorId == null ? null : userService.displayName(String.valueOf(auditorId)));
            Map<String, Object> view = decorate(audit);
            int virtualType = ((Number) view.get("biz_type")).intValue();
            boolean includeStoredType = requestedTypes.contains(
                    ((Number) audit.get("biz_type")).intValue());
            if (!requestedTypes.contains(virtualType) && !includeStoredType) {
                continue;
            }
            if (auditResult != null
                    && ((Number) audit.get("audit_result")).intValue() != auditResult) {
                continue;
            }
            if (virtualType == 4 || virtualType == 5) {
                Object detailValue = view.get("detail");
                if (detailValue instanceof Map<?, ?> detail
                        && detail.get("status") != null
                        && ((Number) detail.get("status")).intValue() == 3) {
                    continue;
                }
            }
            result.add(view);
        }
        return result;
    }

    @Transactional
    public Map<String, Object> review(long auditId, int result, String opinion) {
        CurrentUser.User auditor = CurrentUser.get();
        if (auditor.roleCode() != 3) {
            throw new BusinessException(403, "仅团委管理员可审核");
        }
        if (result != 1 && result != 2) {
            throw new BusinessException("审核结果只能是1或2");
        }
        List<Map<String, Object>> rows = jdbc.query("""
                SELECT audit_id, biz_type, biz_id, submitter_id, auditor_id, audit_result,
                       audit_opinion, submit_time, audit_time
                FROM audit_record WHERE audit_id = ?
                """, JdbcRows::map, auditId);
        if (rows.isEmpty()) {
            throw new BusinessException(404, "审核记录不存在");
        }
        Map<String, Object> audit = rows.get(0);
        if (((Number) audit.get("audit_result")).intValue() != 0) {
            throw new BusinessException("该申请已完成审核");
        }
        int bizType = ((Number) audit.get("biz_type")).intValue();
        long bizId = ((Number) audit.get("biz_id")).longValue();
        String originalOpinion = String.valueOf(audit.getOrDefault("audit_opinion", ""));
        Map<String, Object> affectedClub = null;

        if (bizType == 1) {
            Map<String, Object> club = clubService.findBaseClub(bizId);
            affectedClub = club;
            if (clubService.isProfileChange(originalOpinion)) {
                // Profile values are already stored in the fixed club table columns.
            } else if (result == 1) {
                jdbc.update("""
                        UPDATE club SET status = 1 WHERE club_id = ?
                        """, bizId);
                jdbc.update("""
                        UPDATE club_member SET join_status = 1
                        WHERE club_id = ? AND student_id = ?
                        """, bizId, club.get("leader_id"));
            }
        } else if (bizType == 2) {
            jdbc.update("UPDATE club SET status = ? WHERE club_id = ?",
                    result == 1 ? 2 : 1, bizId);
            if (result == 1) {
                jdbc.update("""
                        UPDATE club_member SET join_status = 2
                        WHERE club_id = ? AND join_status IN (0, 1)
                        """, bizId);
            }
        } else if (bizType == 4 || bizType == 5) {
            String table = bizType == 4 ? "activity" : "volunteer_activity";
            jdbc.update("UPDATE " + table + " SET status = ? WHERE activity_id = ?",
                    result == 1 ? 1 : 2, bizId);
        }

        String finalOpinion = opinion == null ? "" : opinion.trim();
        if (finalOpinion.isEmpty()) {
            finalOpinion = result == 1 ? "同意通过" : "申请已驳回";
        }
        String storedOpinion = finalOpinion;
        if (bizType == 1
                && result == 2
                && !clubService.isProfileChange(originalOpinion)) {
            storedOpinion = clubService.applicationReviewOpinion(
                    affectedClub, finalOpinion);
        }
        jdbc.update("""
                UPDATE audit_record
                SET audit_result = ?, audit_opinion = ?, auditor_id = ?, audit_time = ?
                WHERE audit_id = ?
                """, result, storedOpinion, auditor.studentId(),
                Timestamp.valueOf(LocalDateTime.now()), auditId);

        if (bizType == 1 && !clubService.isProfileChange(originalOpinion)) {
            if (result == 2) {
                jdbc.update("DELETE FROM club_member WHERE club_id = ?", bizId);
                jdbc.update("DELETE FROM club WHERE club_id = ?", bizId);
            }
        }
        return Map.of("audit_id", auditId, "audit_result", result);
    }

    public Map<String, Object> decorate(Map<String, Object> raw) {
        Map<String, Object> audit = new LinkedHashMap<>(raw);
        int storedType = ((Number) audit.get("biz_type")).intValue();
        String opinion = String.valueOf(audit.getOrDefault("audit_opinion", ""));
        boolean profileChange = storedType == 1 && clubService.isProfileChange(opinion);
        int virtualType = profileChange ? 6 : storedType;
        long bizId = ((Number) audit.get("biz_id")).longValue();
        audit.put("biz_type", virtualType);
        if (profileChange) {
            audit.put("audit_opinion", "申请修改社团基础资料");
        }

        if (virtualType == 1 || virtualType == 2 || virtualType == 6) {
            List<Map<String, Object>> clubs = jdbc.query("""
                    SELECT club_id, club_name, category, intro, leader_id, founded_date
                    FROM club WHERE club_id = ?
                    """, JdbcRows::map, bizId);
            if (!clubs.isEmpty()) {
                Map<String, Object> club = clubService.get(bizId);
                audit.put("title", club.get("club_name"));
                audit.put("subtitle", club.get("category"));
                audit.put("detail", club);
            } else {
                Map<String, String> metadata = clubService.parseApplicationOpinion(
                        String.valueOf(audit.get("audit_opinion")));
                audit.put("title", metadata.getOrDefault("club_name", "已清理的社团申请"));
                audit.put("subtitle", metadata.getOrDefault("category", "社团申请"));
                audit.put("audit_opinion", metadata.getOrDefault(
                        "review_opinion", String.valueOf(audit.get("audit_opinion"))));
                audit.put("detail", Map.of(
                        "club_id", bizId,
                        "club_name", audit.get("title"),
                        "category", audit.get("subtitle")));
            }
        } else if (virtualType == 4 || virtualType == 5) {
            Map<String, Object> activity = activityService.decorate(
                    activityService.findRowById(bizId), CurrentUser.get());
            audit.put("title", activity.get("title"));
            audit.put("subtitle", activity.get("location"));
            audit.put("detail", activity);
        } else if (virtualType == 3) {
            List<Map<String, Object>> assessments = jdbc.query("""
                    SELECT a.assess_id, a.club_id, a.academic_year, a.activity_num,
                           a.member_num, a.attend_rate,
                           a.participating_member_count, a.participation_rate,
                           a.activity_rating, a.rating_count, a.admin_score,
                           a.formula_version, a.hour_sum, a.self_score,
                           a.final_score, a.assess_grade, a.assess_status, a.reviewer_id,
                           c.club_name, c.category
                    FROM club_assessment a JOIN club c ON c.club_id = a.club_id
                    WHERE a.assess_id = ?
                    """, JdbcRows::map, bizId);
            Map<String, Object> detail = assessments.stream().findFirst()
                    .orElse(new LinkedHashMap<>());
            audit.put("title", detail.getOrDefault("club_name", "社团考核"));
            audit.put("subtitle", detail.getOrDefault("academic_year", ""));
            audit.put("detail", detail);
        }
        Map<String, Object> applicant = userService.profileMap(
                String.valueOf(audit.get("submitter_id")));
        audit.put("applicant", applicant);
        return audit;
    }

}
