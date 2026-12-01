package com.campus.club.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.campus.club.common.CurrentUser;

@Service
public class DashboardService {

    private final JdbcTemplate jdbc;
    private final ClubService clubService;
    private final ActivityService activityService;
    private final AuditService auditService;
    private final ActivityRatingService activityRatingService;

    public DashboardService(
            JdbcTemplate jdbc,
            ClubService clubService,
            ActivityService activityService,
            AuditService auditService,
            ActivityRatingService activityRatingService) {
        this.jdbc = jdbc;
        this.clubService = clubService;
        this.activityService = activityService;
        this.auditService = auditService;
        this.activityRatingService = activityRatingService;
    }

    public Map<String, Object> dashboard() {
        CurrentUser.User user = CurrentUser.get();
        List<Map<String, Object>> upcoming = activityService.list(null, 1, null, false).stream()
                .filter(item -> String.valueOf(item.get("start_time"))
                        .compareTo(LocalDate.now() + "T00:00:00") >= 0)
                .sorted(java.util.Comparator.comparing(
                        item -> String.valueOf(item.get("start_time"))))
                .limit(4)
                .toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("upcoming", upcoming);
        result.put("activityGuide", List.of(
                Map.of("month", "6月", "value", 12),
                Map.of("month", "7月", "value", 8),
                Map.of("month", "8月", "value", 16),
                Map.of("month", "9月", "value", 22),
                Map.of("month", "10月", "value", 18),
                Map.of("month", "11月", "value", 28)));

        if (user.roleCode() != 3 && hasClubResponsibility(user)) {
            result.put("stats", leaderStats(user));
            result.put("todos", leaderTodos(user));
        } else if (user.roleCode() != 3) {
            result.put("stats", studentStats(user));
            result.put("todos", studentTodos(user));
        } else {
            result.put("stats", adminStats());
            result.put("todos", adminTodos());
        }
        result.put("myRegistrations", activityService.myRegistrations().stream()
                .filter(this::isActiveRegistration)
                .toList());
        return result;
    }

    private List<Map<String, Object>> studentStats(CurrentUser.User user) {
        int clubs = count("""
                SELECT COUNT(*) FROM club_member WHERE student_id = ? AND join_status = 1
                """, user.studentId());
        int registrations = count("""
                SELECT COUNT(*) FROM registration r
                WHERE r.student_id = ? AND r.reg_status = 0
                  AND (
                      EXISTS (
                          SELECT 1 FROM activity a
                          WHERE a.activity_id = r.activity_id AND a.status = 1
                      )
                      OR EXISTS (
                          SELECT 1 FROM volunteer_activity v
                          WHERE v.activity_id = r.activity_id AND v.status = 1
                      )
                  )
                """, user.studentId());
        Map<String, Object> hours = jdbc.query("""
                SELECT total_hours, hour_count FROM volunteer_hour_summary WHERE user_id = ?
                """, (rs, rowNum) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("total_hours", rs.getDouble("total_hours"));
                    row.put("hour_count", rs.getInt("hour_count"));
                    return row;
                },
                user.studentId()).stream().findFirst().orElse(Map.of(
                        "total_hours", 0.0,
                        "hour_count", 0));
        int pending = count("""
                SELECT COUNT(*) FROM audit_record WHERE submitter_id = ? AND audit_result = 0
                """, user.studentId());
        return List.of(
                metric("已加入社团", clubs, "个", "club", "当前在册"),
                metric("进行中报名", registrations, "项", "calendar", "记得按时参加"),
                metric("累计志愿工时", hours.get("total_hours"), "h", "clock",
                        hours.get("hour_count") + " 条已核定记录"),
                metric("待查看审核", pending, "项", "audit", "进度实时同步"));
    }

    private List<Map<String, Object>> leaderStats(CurrentUser.User user) {
        List<Map<String, Object>> clubs = clubService.list(null, null, null).stream()
                .filter(item -> item.get("leader_id").equals(user.studentId()))
                .toList();
        int activities = count("SELECT COUNT(*) FROM activity WHERE organizer_id = ? AND status <> 3",
                user.studentId())
                + count("SELECT COUNT(*) FROM volunteer_activity WHERE organizer_id = ? AND status <> 3",
                        user.studentId());
        int members = clubs.isEmpty() ? 0 : ((Number) clubs.get(0).get("member_count")).intValue();
        int pending = count("""
                SELECT COUNT(*) FROM audit_record WHERE submitter_id = ? AND audit_result = 0
                """, user.studentId());
        return List.of(
                metric("管理的社团", clubs.size(), "个", "club",
                        clubs.isEmpty() ? "暂无社团" : clubs.get(0).get("club_name")),
                metric("我发起的活动", activities, "场", "calendar", "含审核与已发布活动"),
                metric("社团成员", members, "人", "members", "已加入成员"),
                metric("审核处理中", pending, "项", "audit", "请留意审核意见"));
    }

    private boolean hasClubResponsibility(CurrentUser.User user) {
        return clubService.list(null, null, null).stream()
                .filter(item -> user.studentId().equals(item.get("leader_id")))
                .anyMatch(item -> "active".equals(String.valueOf(item.get("status")))
                        || "cancelling".equals(String.valueOf(item.get("status"))));
    }

    private List<Map<String, Object>> adminStats() {
        int pendingAudits = count("SELECT COUNT(*) FROM audit_record WHERE audit_result = 0");
        int activeClubs = clubService.list(null, null, "active").size();
        int pendingAssessments = count(
                "SELECT COUNT(*) FROM club_assessment WHERE assess_status = 0");
        int activities = count("SELECT COUNT(*) FROM activity WHERE status <> 3")
                + count("SELECT COUNT(*) FROM volunteer_activity WHERE status <> 3");
        return List.of(
                metric("待审核事项", pendingAudits, "项", "audit", "社团与活动申请"),
                metric("在册社团", activeClubs, "个", "club", "审核通过并正常运营"),
                metric("待审定考核", pendingAssessments, "项", "chart", "当前学年"),
                metric("活动总数", activities, "场", "calendar", "文体与志愿活动"));
    }

    private List<Map<String, Object>> studentTodos(CurrentUser.User user) {
        List<Map<String, Object>> todos = new ArrayList<>();
        addRatingReminder(todos, user.studentId());
        List<Map<String, Object>> upcoming = activityService.myRegistrations().stream()
                .filter(this::isActiveRegistration)
                .toList();
        if (!upcoming.isEmpty()) {
            @SuppressWarnings("unchecked")
            Map<String, Object> activity = (Map<String, Object>) upcoming.get(0).get("activity");
            todos.add(todo(
                    "查看即将参加的活动",
                    activity.get("title") + " · " + activity.get("start_time"),
                    "green",
                    "查看报名",
                    "/personal/records"));
        }
        if (count("""
                SELECT COUNT(*) FROM volunteer_activity WHERE organizer_id = ? AND status = 1
                """, user.studentId()) > 0) {
            todos.add(todo("维护志愿活动",
                    "活动发布后，由你负责签到、总结和工时核定。",
                    "orange",
                    "活动签到",
                    "/activities/signin"));
        }
        if (todos.isEmpty()) {
            todos.add(todo("浏览活动",
                    "目前没有待处理事项，可以报名新的校园活动。",
                    "blue",
                    "浏览活动",
                    "/activities/plaza"));
        }
        return todos;
    }

    private List<Map<String, Object>> leaderTodos(CurrentUser.User user) {
        int pendingMembers = count("""
                SELECT COUNT(*) FROM club_member m JOIN club c ON c.club_id = m.club_id
                WHERE c.leader_id = ? AND m.join_status = 0
                """, user.studentId());
        List<Map<String, Object>> todos = new ArrayList<>();
        addRatingReminder(todos, user.studentId());
        todos.add(todo("维护社团基础资料",
                "资料变更提交后由团委管理员审核。",
                "green",
                "维护资料",
                "/club/manage"));
        todos.add(todo("处理入社申请",
                "当前有 " + pendingMembers + " 条待处理申请。",
                "orange",
                "成员管理",
                "/club/manage"));
        todos.add(todo("管理负责的活动",
                "查看报名名单，完成签到与活动总结。",
                "blue",
                "活动签到",
                "/activities/signin"));
        return todos;
    }

    private void addRatingReminder(List<Map<String, Object>> todos, String studentId) {
        List<Map<String, Object>> reminders =
                activityRatingService.pendingReminders(studentId);
        if (reminders.isEmpty()) {
            return;
        }
        Map<String, Object> reminder = reminders.get(0);
        long activityId = ((Number) reminder.get("activity_id")).longValue();
        todos.add(todo(
                "为已结束活动评分",
                reminder.get("club_name") + " · " + reminder.get("title")
                        + " 已结束，请用五分制分享你的体验。",
                "blue",
                "去评分",
                "/personal/records?rate=" + activityId));
    }

    private List<Map<String, Object>> adminTodos() {
        return auditService.list("1,2,4,5", 0).stream()
                .limit(3)
                .map(audit -> todo(
                        String.valueOf(audit.get("title")),
                        String.valueOf(audit.get("submitter_name")) + " 提交了新的业务申请",
                        ((Number) audit.get("biz_type")).intValue() == 4
                                || ((Number) audit.get("biz_type")).intValue() == 5
                                ? "orange" : "green",
                        "立即审核",
                        ((Number) audit.get("biz_type")).intValue() == 4
                                || ((Number) audit.get("biz_type")).intValue() == 5
                                ? "/admin/audits/activities" : "/admin/audits/clubs"))
                .toList();
    }

    private Map<String, Object> metric(
            String label, Object value, String suffix, String icon, Object hint) {
        return Map.of(
                "label", label,
                "value", value,
                "suffix", suffix,
                "icon", icon,
                "hint", hint);
    }

    private Map<String, Object> todo(
            String title, String description, String tone, String action, String route) {
        return Map.of(
                "title", title,
                "description", description,
                "tone", tone,
                "action", action,
                "route", route);
    }

    private int count(String sql, Object... arguments) {
        Integer value = jdbc.queryForObject(sql, Integer.class, arguments);
        return value == null ? 0 : value;
    }

    private boolean isActiveRegistration(Map<String, Object> registration) {
        if (((Number) registration.get("reg_status")).intValue() == 2) {
            return false;
        }
        Object activityValue = registration.get("activity");
        if (!(activityValue instanceof Map<?, ?> activity)
                || activity.get("status") == null) {
            return false;
        }
        return ((Number) activity.get("status")).intValue() == 1;
    }
}
