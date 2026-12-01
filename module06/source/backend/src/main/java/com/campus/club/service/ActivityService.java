package com.campus.club.service;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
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
public class ActivityService {

    public static final String SPORTS = "sports";
    public static final String VOLUNTEER = "volunteer";

    private final JdbcTemplate jdbc;
    private final UserService userService;
    private final ClubService clubService;
    private final ActivityRatingService activityRatingService;

    public ActivityService(
            JdbcTemplate jdbc,
            UserService userService,
            ClubService clubService,
            ActivityRatingService activityRatingService) {
        this.jdbc = jdbc;
        this.userService = userService;
        this.clubService = clubService;
        this.activityRatingService = activityRatingService;
    }

    public List<Map<String, Object>> list(
            String activityType,
            Integer status,
            String keyword,
            boolean mine) {
        CurrentUser.User user = CurrentUser.get();
        List<Map<String, Object>> all = new ArrayList<>();
        if (activityType == null || activityType.isBlank() || SPORTS.equals(activityType)) {
            all.addAll(sportsRows());
        }
        if (activityType == null || activityType.isBlank() || VOLUNTEER.equals(activityType)) {
            all.addAll(volunteerRows());
        }

        String search = keyword == null ? "" : keyword.trim().toLowerCase();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : all) {
            Map<String, Object> activity = decorate(row, user);
            int activityStatus = ((Number) activity.get("status")).intValue();
            if (activityStatus == 3) {
                continue;
            }
            boolean isOwner = Objects.equals(activity.get("organizer_id"), user.studentId());
            boolean hasRegistration = activity.get("my_registration") != null;
            boolean visible = user.roleCode() == 3
                    || activityStatus == 1
                    || isOwner
                    || hasRegistration;
            if (!visible || (mine && !isOwner)) {
                continue;
            }
            if (status != null && activityStatus != status) {
                continue;
            }
            String searchable = (activity.get("title") + " " + activity.get("location"))
                    .toLowerCase();
            if (!search.isEmpty() && !searchable.contains(search)) {
                continue;
            }
            result.add(activity);
        }
        result.sort(Comparator.comparing(
                item -> String.valueOf(item.getOrDefault("create_time", "")),
                Comparator.reverseOrder()));
        return result;
    }

    @Transactional
    public Map<String, Object> create(Map<String, Object> body) {
        CurrentUser.User user = CurrentUser.get();
        if (user.roleCode() == 3) {
            throw new BusinessException(403, "团委管理员不能发起活动");
        }
        String type = JdbcRows.text(body, "activity_type", true);
        if (!SPORTS.equals(type) && !VOLUNTEER.equals(type)) {
            throw new BusinessException("活动类型不正确");
        }
        String title = JdbcRows.text(body, "title", true);
        String content = JdbcRows.text(body, "content", false);
        String startTime = JdbcRows.text(body, "start_time", true);
        String endTime = JdbcRows.text(body, "end_time", true);
        String location = JdbcRows.text(body, "location", true);
        LocalDateTime start = parseDateTime(startTime, "开始时间");
        LocalDateTime end = parseDateTime(endTime, "结束时间");
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        if (start.toLocalDate().isBefore(today)) {
            throw new BusinessException("活动开始日期不能早于今天");
        }
        if (end.toLocalDate().isBefore(today)) {
            throw new BusinessException("活动结束日期不能早于今天");
        }
        if (!end.isAfter(start)) {
            throw new BusinessException("结束时间必须晚于开始时间");
        }

        long activityId;
        if (SPORTS.equals(type)) {
            long clubId = JdbcRows.longValue(body, "club_id", 0);
            Map<String, Object> club = clubService.findBaseClub(clubId);
            if (!Objects.equals(club.get("leader_id"), user.studentId())
                    || !"active".equals(clubService.decorate(club).get("status"))) {
                throw new BusinessException(403, "文体活动必须选择由你管理且正常运营的社团");
            }
            activityId = insertAndReturnId("""
                    INSERT INTO activity
                    (club_id, organizer_id, title, content, start_time, end_time, location,
                     capacity, summary, status, create_time)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL, 0, ?)
                    """,
                    clubId,
                    user.studentId(),
                    title,
                    content,
                    Timestamp.valueOf(start),
                    Timestamp.valueOf(end),
                    location,
                    JdbcRows.integer(body, "capacity", 1),
                    Timestamp.valueOf(LocalDateTime.now()));
        } else {
            activityId = insertAndReturnId("""
                    INSERT INTO volunteer_activity
                    (organizer_id, title, content, start_time, end_time, location,
                     volunteer_num, volunteer_hours, summary, status)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL, 0)
                    """,
                    user.studentId(),
                    title,
                    content,
                    Timestamp.valueOf(start),
                    Timestamp.valueOf(end),
                    location,
                    JdbcRows.integer(body, "volunteer_num", 1),
                    body.get("volunteer_hours") == null ? 0 : body.get("volunteer_hours"));
        }

        int bizType = SPORTS.equals(type) ? 4 : 5;
        insertAudit(bizType, activityId, user.studentId(), "提交活动申请");
        return decorate(findRow(type, activityId), user);
    }

    @Transactional
    public Map<String, Object> register(String type, long activityId) {
        CurrentUser.User user = CurrentUser.get();
        if (user.roleCode() == 3) {
            throw new BusinessException(403, "团委管理员不能报名活动");
        }
        Map<String, Object> activity = decorate(findRow(type, activityId), user);
        if (((Number) activity.get("status")).intValue() != 1) {
            throw new BusinessException("活动当前不可报名");
        }
        List<Map<String, Object>> existing = jdbc.query("""
                SELECT reg_status FROM registration WHERE activity_id = ? AND student_id = ?
                """, JdbcRows::map, activityId, user.studentId());
        if (!existing.isEmpty() && ((Number) existing.get(0).get("reg_status")).intValue() != 2) {
            throw new BusinessException("你已经报名该活动");
        }
        int capacity = ((Number) activity.get("capacity")).intValue();
        int registered = ((Number) activity.get("registered_count")).intValue();
        if (registered >= capacity) {
            throw new BusinessException("活动名额已满");
        }
        int participantRole = VOLUNTEER.equals(type) ? 2 : 1;
        if (existing.isEmpty()) {
            jdbc.update("""
                    INSERT INTO registration
                    (activity_id, student_id, reg_status, reg_time, participant_role)
                    VALUES (?, ?, 0, ?, ?)
                    """, activityId, user.studentId(), Timestamp.valueOf(LocalDateTime.now()),
                    participantRole);
        } else {
            jdbc.update("""
                    UPDATE registration
                    SET reg_status = 0, reg_time = ?, participant_role = ?
                    WHERE activity_id = ? AND student_id = ?
                    """, Timestamp.valueOf(LocalDateTime.now()), participantRole,
                    activityId, user.studentId());
        }
        return jdbc.query("""
                SELECT activity_id, student_id, reg_status, reg_time, participant_role
                FROM registration WHERE activity_id = ? AND student_id = ?
                """, JdbcRows::map, activityId, user.studentId()).get(0);
    }

    @Transactional
    public Map<String, Object> cancelRegistration(String type, long activityId) {
        Map<String, Object> activity = findRow(type, activityId);
        if (((Number) activity.get("status")).intValue() != 1) {
            throw new BusinessException("活动已结束或当前不可取消报名");
        }
        int updated = jdbc.update("""
                UPDATE registration SET reg_status = 2
                WHERE activity_id = ? AND student_id = ? AND reg_status = 0
                """, activityId, CurrentUser.get().studentId());
        if (updated == 0) {
            throw new BusinessException(404, "未找到可取消的报名记录");
        }
        return Map.of("success", true);
    }

    public List<Map<String, Object>> myRegistrations() {
        CurrentUser.User user = CurrentUser.get();
        List<Map<String, Object>> rows = jdbc.query("""
                SELECT activity_id, student_id, reg_status, reg_time, participant_role
                FROM registration WHERE student_id = ?
                ORDER BY reg_time DESC
                """, JdbcRows::map, user.studentId());
        for (Map<String, Object> row : rows) {
            long activityId = ((Number) row.get("activity_id")).longValue();
            Map<String, Object> base = findRowById(activityId);
            row.put("activity_type", base.get("activity_type"));
            row.put(
                    "registration_id",
                    String.valueOf(base.get("activity_type")) + "-" + activityId);
            row.put("activity", decorate(base, user));
        }
        return rows;
    }

    public List<Map<String, Object>> registrations(String type, long activityId) {
        Map<String, Object> base = findRow(type, activityId);
        CurrentUser.User user = CurrentUser.get();
        if (user.roleCode() != 3 && !Objects.equals(base.get("organizer_id"), user.studentId())) {
            throw new BusinessException(403, "仅活动负责人可查看报名名单");
        }
        List<Map<String, Object>> rows = jdbc.query("""
                SELECT r.activity_id, r.student_id, r.reg_status, r.reg_time, r.participant_role,
                       sign.sign_time, sign.sign_type
                FROM registration r
                LEFT JOIN activity_sign sign
                  ON sign.activity_id = r.activity_id AND sign.student_id = r.student_id
                WHERE r.activity_id = ? AND r.reg_status <> 2
                ORDER BY r.reg_time
                """, JdbcRows::map, activityId);
        rows.forEach(row -> userService.enrich(
                row, "student_id", "student_name", "college_name", "phone"));
        return rows;
    }

    @Transactional
    public Map<String, Object> signIn(String type, long activityId, Map<String, Object> body) {
        Map<String, Object> activity = findRow(type, activityId);
        CurrentUser.User user = CurrentUser.get();
        if (!Objects.equals(activity.get("organizer_id"), user.studentId())) {
            throw new BusinessException(403, "仅活动负责人可执行签到");
        }
        int status = ((Number) activity.get("status")).intValue();
        if (status != 1) {
            throw new BusinessException("活动当前不可签到");
        }
        String studentId = JdbcRows.text(body, "student_id", true);
        int signType = JdbcRows.integer(body, "sign_type", 2);
        int updated = jdbc.update("""
                UPDATE registration SET reg_status = 1
                WHERE activity_id = ? AND student_id = ? AND reg_status = 0
                """, activityId, studentId);
        if (updated == 0) {
            throw new BusinessException("该学生未报名或已完成签到");
        }
        jdbc.update("""
                INSERT INTO activity_sign (activity_id, student_id, sign_time, sign_type)
                VALUES (?, ?, ?, ?)
                """, activityId, studentId, Timestamp.valueOf(LocalDateTime.now()), signType);
        if (VOLUNTEER.equals(type)) {
            createHourIfAbsent(
                    activityId,
                    studentId,
                    ((Number) activity.get("volunteer_hours")).doubleValue(),
                    null,
                    "签到后自动生成，等待负责人核定。");
            refreshStudentHourSummary(studentId);
        }
        return jdbc.query("""
                SELECT sign_id, activity_id, student_id, sign_time, sign_type
                FROM activity_sign WHERE activity_id = ? AND student_id = ?
                """, JdbcRows::map, activityId, studentId).get(0);
    }

    @Transactional
    public Map<String, Object> saveSummary(String type, long activityId, String summary) {
        Map<String, Object> activity = findRow(type, activityId);
        requireOwner(activity);
        if (((Number) activity.get("status")).intValue() != 1) {
            throw new BusinessException("活动当前不可编辑总结");
        }
        String table = VOLUNTEER.equals(type) ? "volunteer_activity" : "activity";
        jdbc.update("UPDATE " + table + " SET summary = ? WHERE activity_id = ?",
                summary, activityId);
        return decorate(findRow(type, activityId), CurrentUser.get());
    }

    @Transactional
    public Map<String, Object> finish(String type, long activityId, String summary) {
        Map<String, Object> activity = findRow(type, activityId);
        requireOwner(activity);
        if (((Number) activity.get("status")).intValue() != 1) {
            throw new BusinessException("活动当前不可结束");
        }
        if (summary == null || summary.isBlank()) {
            throw new BusinessException("请先填写活动总结");
        }
        String table = VOLUNTEER.equals(type) ? "volunteer_activity" : "activity";
        jdbc.update("UPDATE " + table + " SET summary = ?, status = 3 WHERE activity_id = ?",
                summary, activityId);
        if (VOLUNTEER.equals(type)) {
            double hours = ((Number) activity.get("volunteer_hours")).doubleValue();
            for (Map<String, Object> registration : jdbc.query("""
                    SELECT student_id FROM registration
                    WHERE activity_id = ? AND reg_status = 1
                    """, JdbcRows::map, activityId)) {
                createHourIfAbsent(
                        activityId,
                        String.valueOf(registration.get("student_id")),
                        hours,
                        null,
                        "活动结束自动生成，等待核定。");
                refreshStudentHourSummary(String.valueOf(registration.get("student_id")));
            }
        }
        return decorate(findRow(type, activityId), CurrentUser.get());
    }

    public List<Map<String, Object>> activityHours(long activityId) {
        Map<String, Object> activity = findRow(VOLUNTEER, activityId);
        requireOwner(activity);
        if (((Number) activity.get("status")).intValue() != 3) {
            throw new BusinessException("活动结束后才能核定志愿工时");
        }
        return activityHourRows(activityId);
    }

    @Transactional
    public Map<String, Object> reviewHour(
            long activityId,
            long hourId,
            Map<String, Object> body) {
        Map<String, Object> activity = findRow(VOLUNTEER, activityId);
        requireOwner(activity);
        if (((Number) activity.get("status")).intValue() != 3) {
            throw new BusinessException("活动结束后才能核定志愿工时");
        }
        List<Map<String, Object>> rows = jdbc.query("""
                SELECT hour_id, student_id, hours, hour_status
                FROM volunteer_hour
                WHERE hour_id = ? AND activity_id = ?
                """, JdbcRows::map, hourId, activityId);
        if (rows.isEmpty()) {
            throw new BusinessException(404, "志愿工时记录不存在");
        }
        Map<String, Object> hour = rows.get(0);
        int hourStatus = JdbcRows.integer(body, "hour_status", 0);
        if (hourStatus != 1 && hourStatus != 2) {
            throw new BusinessException("工时核定结果只能是1或2");
        }
        double reviewedHours = number(body.get("hours"),
                ((Number) hour.get("hours")).doubleValue());
        if (reviewedHours < 0) {
            throw new BusinessException("认定工时不能为负数");
        }
        String remark = JdbcRows.text(body, "remark", false);
        if (remark.isEmpty()) {
            remark = hourStatus == 1 ? "负责人已核定" : "负责人不予认定";
        }
        jdbc.update("""
                UPDATE volunteer_hour
                SET hours = ?, hour_status = ?, approver_id = ?, remark = ?
                WHERE hour_id = ? AND activity_id = ?
                """,
                reviewedHours,
                hourStatus,
                CurrentUser.get().studentId(),
                remark,
                hourId,
                activityId);
        String studentId = String.valueOf(hour.get("student_id"));
        refreshStudentHourSummary(studentId);
        return activityHourRows(activityId).stream()
                .filter(item -> ((Number) item.get("hour_id")).longValue() == hourId)
                .findFirst()
                .orElseThrow(() -> new BusinessException(500, "工时核定结果读取失败"));
    }

    public List<Map<String, Object>> myRecords() {
        CurrentUser.User user = CurrentUser.get();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> registration : myRegistrations()) {
            if (((Number) registration.get("reg_status")).intValue() == 2) {
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> activity = (Map<String, Object>) registration.get("activity");
            Map<String, Object> row = new LinkedHashMap<>(registration);
            row.put("record_kind", "registration");
            row.put("activity", activity);
            activityRatingService.decorateRecord(row, user.studentId());
            result.add(row);
        }
        List<Map<String, Object>> all = new ArrayList<>();
        all.addAll(sportsRows());
        all.addAll(volunteerRows());
        for (Map<String, Object> base : all) {
            int status = ((Number) base.get("status")).intValue();
            if (Objects.equals(base.get("organizer_id"), user.studentId())
                    && (status == 1 || status == 3)) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("activity_type", base.get("activity_type"));
                row.put("activity_id", base.get("activity_id"));
                row.put("student_id", user.studentId());
                row.put("reg_status", null);
                row.put("participant_role", 3);
                row.put("record_kind", "organized");
                row.put("activity", decorate(base, user));
                result.add(row);
            }
        }
        result.sort(Comparator.comparing(
                item -> String.valueOf(((Map<?, ?>) item.get("activity")).get("start_time")),
                Comparator.reverseOrder()));
        return result;
    }

    public Map<String, Object> activityRating(long activityId) {
        return activityRatingService.rating(activityId);
    }

    @Transactional
    public Map<String, Object> rateActivity(long activityId, int score) {
        return activityRatingService.save(activityId, score);
    }

    @Transactional
    public Map<String, Object> volunteerHours() {
        CurrentUser.User user = CurrentUser.get();
        refreshStudentHourSummary(user.studentId());
        Map<String, Object> summary = jdbc.query("""
                SELECT user_id AS student_id, total_hours, hour_count, volunteer_times
                FROM volunteer_hour_summary WHERE user_id = ?
                """, JdbcRows::map, user.studentId()).stream().findFirst().orElseGet(() -> {
                    Map<String, Object> empty = new LinkedHashMap<>();
                    empty.put("student_id", user.studentId());
                    empty.put("total_hours", 0.0);
                    empty.put("hour_count", 0);
                    empty.put("volunteer_times", 0);
                    return empty;
                });
        List<Map<String, Object>> records = jdbc.query("""
                SELECT h.hour_id, h.activity_id, h.student_id, h.hours, h.hour_status,
                       h.approver_id, h.create_time, h.remark,
                       v.title AS activity_title, v.start_time AS activity_start_time,
                       v.location
                FROM volunteer_hour h
                LEFT JOIN volunteer_activity v ON v.activity_id = h.activity_id
                WHERE h.student_id = ?
                ORDER BY v.start_time DESC, h.hour_id DESC
                """, JdbcRows::map, user.studentId());
        return Map.of("summary", summary, "records", records);
    }

    public List<Map<String, Object>> volunteerHourRanking() {
        String viewerId = CurrentUser.get().studentId();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (CurrentUser.User student : userService.students()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("student_id", student.studentId());
            row.put("student_name", student.studentName());
            row.put("college_name", student.collegeName());
            Map<String, Object> summary = jdbc.query("""
                    SELECT total_hours, hour_count, volunteer_times
                    FROM volunteer_hour_summary WHERE user_id = ?
                    """, JdbcRows::map, student.studentId()).stream().findFirst()
                    .orElseGet(LinkedHashMap::new);
            row.put("total_hours", summary.getOrDefault("total_hours", 0.0));
            row.put("hour_count", summary.getOrDefault("hour_count", 0));
            row.put("volunteer_times", summary.getOrDefault("volunteer_times", 0));
            row.put("like_count", count("""
                    SELECT COUNT(*) FROM volunteer_hour_like WHERE target_student_id = ?
                    """, student.studentId()));
            row.put("liked_by_me", count("""
                    SELECT COUNT(*) FROM volunteer_hour_like
                    WHERE target_student_id = ? AND liker_student_id = ?
                    """, student.studentId(), viewerId) > 0);
            rows.add(row);
        }
        rows.sort((left, right) -> {
            int comparison = Double.compare(
                    ((Number) right.get("total_hours")).doubleValue(),
                    ((Number) left.get("total_hours")).doubleValue());
            if (comparison == 0) {
                comparison = Integer.compare(
                        ((Number) right.get("volunteer_times")).intValue(),
                        ((Number) left.get("volunteer_times")).intValue());
            }
            if (comparison == 0) {
                comparison = Integer.compare(
                        ((Number) right.get("hour_count")).intValue(),
                        ((Number) left.get("hour_count")).intValue());
            }
            if (comparison == 0) {
                comparison = String.valueOf(left.get("student_id"))
                        .compareTo(String.valueOf(right.get("student_id")));
            }
            return comparison;
        });
        Object previousHours = null;
        int previousRank = 0;
        for (int index = 0; index < rows.size(); index++) {
            Map<String, Object> row = rows.get(index);
            Object hours = row.get("total_hours");
            if (previousHours == null
                    || Double.compare(
                            ((Number) previousHours).doubleValue(),
                            ((Number) hours).doubleValue()) != 0) {
                previousRank = index + 1;
                previousHours = hours;
            }
            row.put("rank_no", previousRank);
        }
        return rows;
    }

    @Transactional
    public Map<String, Object> toggleVolunteerHourLike(String targetStudentId) {
        CurrentUser.User user = CurrentUser.get();
        if (user.roleCode() == 3) {
            throw new BusinessException(403, "团委管理员不能给志愿排行点赞");
        }
        if (Objects.equals(user.studentId(), targetStudentId)) {
            throw new BusinessException("不能给自己的志愿排行点赞");
        }
        if (!userService.isStudent(targetStudentId)) {
            throw new BusinessException(404, "学生不存在");
        }
        Integer existing = jdbc.queryForObject("""
                SELECT COUNT(*) FROM volunteer_hour_like
                WHERE liker_student_id = ? AND target_student_id = ?
                """, Integer.class, user.studentId(), targetStudentId);
        boolean liked;
        if (existing != null && existing > 0) {
            jdbc.update("""
                    DELETE FROM volunteer_hour_like
                    WHERE liker_student_id = ? AND target_student_id = ?
                    """, user.studentId(), targetStudentId);
            liked = false;
        } else {
            jdbc.update("""
                    INSERT INTO volunteer_hour_like (liker_student_id, target_student_id)
                    VALUES (?, ?)
                    """, user.studentId(), targetStudentId);
            liked = true;
        }
        Integer likeCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM volunteer_hour_like
                WHERE target_student_id = ?
                """, Integer.class, targetStudentId);
        return Map.of(
                "target_student_id", targetStudentId,
                "liked", liked,
                "like_count", likeCount == null ? 0 : likeCount);
    }

    public Map<String, Object> findRow(String type, long activityId) {
        if (!SPORTS.equals(type) && !VOLUNTEER.equals(type)) {
            throw new BusinessException("活动类型不正确");
        }
        List<Map<String, Object>> rows = VOLUNTEER.equals(type)
                ? jdbc.query(volunteerSql() + " WHERE v.activity_id = ?", JdbcRows::map, activityId)
                : jdbc.query(sportsSql() + " WHERE a.activity_id = ?", JdbcRows::map, activityId);
        if (rows.isEmpty()) {
            throw new BusinessException(404, "活动不存在");
        }
        return rows.get(0);
    }

    public Map<String, Object> findRowById(long activityId) {
        List<Map<String, Object>> sports = jdbc.query(
                sportsSql() + " WHERE a.activity_id = ?", JdbcRows::map, activityId);
        if (!sports.isEmpty()) {
            return sports.get(0);
        }
        List<Map<String, Object>> volunteers = jdbc.query(
                volunteerSql() + " WHERE v.activity_id = ?", JdbcRows::map, activityId);
        if (!volunteers.isEmpty()) {
            return volunteers.get(0);
        }
        throw new BusinessException(404, "活动不存在");
    }

    public Map<String, Object> decorate(Map<String, Object> base, CurrentUser.User viewer) {
        Map<String, Object> activity = new LinkedHashMap<>(base);
        long activityId = ((Number) activity.get("activity_id")).longValue();
        String type = String.valueOf(activity.get("activity_type"));
        int capacity = VOLUNTEER.equals(type)
                ? ((Number) activity.get("volunteer_num")).intValue()
                : ((Number) activity.get("capacity")).intValue();
        int registered = count("""
                SELECT COUNT(*) FROM registration
                WHERE activity_id = ? AND reg_status <> 2
                """, activityId);
        int signed = count("""
                SELECT COUNT(*) FROM registration
                WHERE activity_id = ? AND reg_status = 1
                """, activityId);
        Map<String, Object> myRegistration = jdbc.query("""
                SELECT activity_id, student_id, reg_status, reg_time, participant_role
                FROM registration
                WHERE activity_id = ? AND student_id = ? AND reg_status <> 2
                """, JdbcRows::map, activityId, viewer.studentId()).stream().findFirst().orElse(null);
        activity.put("activity_type_label", VOLUNTEER.equals(type) ? "志愿活动" : "文体活动");
        activity.put("capacity", capacity);
        activity.put("registered_count", registered);
        activity.put("signed_count", signed);
        activity.put("remaining_count", Math.max(0, capacity - registered));
        activity.put("is_manager", Objects.equals(activity.get("organizer_id"), viewer.studentId()));
        activity.put("my_registration", myRegistration);
        activity.put("can_register", viewer.roleCode() != 3
                && ((Number) activity.get("status")).intValue() == 1
                && myRegistration == null
                && registered < capacity);
        return activity;
    }

    private void requireOwner(Map<String, Object> activity) {
        if (!Objects.equals(activity.get("organizer_id"), CurrentUser.get().studentId())) {
            throw new BusinessException(403, "仅活动负责人可执行该操作");
        }
    }

    private List<Map<String, Object>> sportsRows() {
        List<Map<String, Object>> rows = jdbc.query(sportsSql(), JdbcRows::map);
        rows.forEach(row -> userService.enrich(
                row, "organizer_id", "organizer_name", "organizer_college", null));
        return rows;
    }

    private List<Map<String, Object>> volunteerRows() {
        List<Map<String, Object>> rows = jdbc.query(volunteerSql(), JdbcRows::map);
        rows.forEach(row -> userService.enrich(
                row, "organizer_id", "organizer_name", "organizer_college", null));
        return rows;
    }

    private String sportsSql() {
        return """
                SELECT a.activity_id, 'sports' AS activity_type, a.club_id, c.club_name,
                       c.category AS club_category,
                       a.organizer_id, a.title, a.content,
                       a.start_time, a.end_time, a.location, a.capacity,
                       a.summary, a.status, a.create_time
                FROM activity a
                JOIN club c ON c.club_id = a.club_id
                """;
    }

    private String volunteerSql() {
        return """
                SELECT v.activity_id, 'volunteer' AS activity_type, NULL AS club_id,
                       '个人发起' AS club_name, v.organizer_id,
                       v.title, v.content, v.start_time, v.end_time, v.location,
                       v.volunteer_num, v.volunteer_hours, v.summary, v.status,
                       (SELECT MIN(a.submit_time) FROM audit_record a
                        WHERE a.biz_type = 5 AND a.biz_id = v.activity_id) AS create_time
                FROM volunteer_activity v
                """;
    }

    private void insertAudit(int bizType, long businessId, String submitterId, String opinion) {
        jdbc.update("""
                INSERT INTO audit_record
                (biz_type, biz_id, submitter_id, auditor_id, audit_result, audit_opinion, submit_time, audit_time)
                VALUES (?, ?, ?, ?, 0, ?, ?, NULL)
                """, bizType, businessId, submitterId, userService.firstAdminId(),
                opinion, Timestamp.valueOf(LocalDateTime.now()));
    }

    private void createHourIfAbsent(
            long activityId,
            String studentId,
            double hours,
            String approverId,
            String remark) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM volunteer_hour
                WHERE activity_id = ? AND student_id = ?
                """, Integer.class, activityId, studentId);
        if (count != null && count > 0) {
            return;
        }
        jdbc.update("""
                INSERT INTO volunteer_hour
                (activity_id, student_id, hours, hour_status, approver_id, create_time, remark)
                VALUES (?, ?, ?, 0, ?, ?, ?)
                """, activityId, studentId, hours, approverId,
                Timestamp.valueOf(LocalDateTime.now()), remark);
    }

    private List<Map<String, Object>> activityHourRows(long activityId) {
        List<Map<String, Object>> rows = jdbc.query("""
                SELECT h.hour_id, h.activity_id, h.student_id,
                       h.hours, h.hour_status, h.approver_id,
                       h.create_time, h.remark, sign.sign_time
                FROM volunteer_hour h
                LEFT JOIN activity_sign sign
                  ON sign.activity_id = h.activity_id AND sign.student_id = h.student_id
                WHERE h.activity_id = ?
                ORDER BY sign.sign_time, h.hour_id
                """, JdbcRows::map, activityId);
        for (Map<String, Object> row : rows) {
            userService.enrich(row, "student_id", "student_name", "college_name", null);
            Object approverId = row.get("approver_id");
            row.put("approver_name",
                    approverId == null ? null : userService.displayName(String.valueOf(approverId)));
        }
        return rows;
    }

    private void refreshStudentHourSummary(String studentId) {
        Map<String, Object> aggregate = jdbc.query("""
                SELECT COALESCE(SUM(CASE WHEN hour_status = 1 THEN hours ELSE 0 END), 0)
                           AS total_hours,
                       COALESCE(SUM(CASE WHEN hour_status = 1 THEN 1 ELSE 0 END), 0)
                           AS hour_count
                FROM volunteer_hour
                WHERE student_id = ?
                """, JdbcRows::map, studentId).get(0);
        int volunteerTimes = count("""
                SELECT COUNT(*) FROM registration
                WHERE student_id = ? AND participant_role = 2 AND reg_status = 1
                """, studentId);
        jdbc.update("""
                INSERT INTO volunteer_hour_summary
                (user_id, total_hours, hour_count, volunteer_times)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    total_hours = VALUES(total_hours),
                    hour_count = VALUES(hour_count),
                    volunteer_times = VALUES(volunteer_times)
                """,
                studentId,
                ((Number) aggregate.get("total_hours")).doubleValue(),
                ((Number) aggregate.get("hour_count")).intValue(),
                volunteerTimes);
    }

    private double number(Object value, double defaultValue) {
        if (value == null || String.valueOf(value).isBlank()) {
            return defaultValue;
        }
        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException error) {
            throw new BusinessException("工时必须是有效数字");
        }
    }

    private int count(String sql, Object... arguments) {
        Integer value = jdbc.queryForObject(sql, Integer.class, arguments);
        return value == null ? 0 : value;
    }

    private LocalDateTime parseDateTime(String value, String label) {
        try {
            return LocalDateTime.parse(value.trim().replace(' ', 'T'));
        } catch (DateTimeParseException error) {
            throw new BusinessException(label + "格式不正确，应为 YYYY-MM-DDTHH:mm:ss");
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
            throw new BusinessException(500, "未能生成活动编号");
        }
        return key.longValue();
    }
}
