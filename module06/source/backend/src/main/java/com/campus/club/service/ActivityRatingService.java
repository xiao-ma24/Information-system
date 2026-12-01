package com.campus.club.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campus.club.common.BusinessException;
import com.campus.club.common.CurrentUser;
import com.campus.club.common.JdbcRows;

@Service
public class ActivityRatingService {

    private final JdbcTemplate jdbc;

    public ActivityRatingService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> rating(long activityId) {
        CurrentUser.User user = CurrentUser.get();
        Map<String, Object> activity = findActivity(activityId);
        boolean participant = isSignedParticipant(activityId, user.studentId());
        Map<String, Object> myRating = myRating(activityId, user.studentId());
        Map<String, Object> aggregate = activityAggregate(activityId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("activity_id", activityId);
        result.put("activity_title", activity.get("title"));
        result.put("can_rate",
                user.roleCode() != 3
                && ((Number) activity.get("status")).intValue() == 3
                && participant);
        result.put("my_rating", myRating);
        result.put("average_score", aggregate.get("average_score"));
        result.put("rating_count", aggregate.get("rating_count"));
        result.put("distribution", ratingDistribution(activityId));
        return result;
    }

    @Transactional
    public Map<String, Object> save(long activityId, int score) {
        CurrentUser.User user = CurrentUser.get();
        if (user.roleCode() == 3) {
            throw new BusinessException(403, "团委管理员不能给活动打分");
        }
        if (score < 1 || score > 5) {
            throw new BusinessException("评分必须是 1 至 5 分");
        }
        Map<String, Object> activity = findActivity(activityId);
        if (((Number) activity.get("status")).intValue() != 3) {
            throw new BusinessException("活动结束后才能评分");
        }
        if (!isSignedParticipant(activityId, user.studentId())) {
            throw new BusinessException(403, "只有完成签到的活动参与者可以评分");
        }
        jdbc.update("""
                INSERT INTO sports_activity_rating
                (activity_id, student_id, score, rate_time)
                VALUES (?, ?, ?, CURRENT_TIMESTAMP)
                ON DUPLICATE KEY UPDATE score = VALUES(score), rate_time = CURRENT_TIMESTAMP
                """, activityId, user.studentId(), score);
        return rating(activityId);
    }

    public Map<String, Object> clubRating(long clubId) {
        Map<String, Object> result = jdbc.query("""
                SELECT COUNT(*) AS rating_count,
                       ROUND(AVG(r.score), 1) AS average_score
                FROM sports_activity_rating r
                JOIN activity a ON a.activity_id = r.activity_id
                WHERE a.club_id = ? AND a.status = 3
                """, JdbcRows::map, clubId).get(0);
        result.put("rating_average", result.get("average_score"));
        return result;
    }

    public List<Map<String, Object>> pendingReminders(String studentId) {
        return jdbc.query("""
                SELECT a.activity_id, a.title, a.end_time, c.club_name
                FROM activity a
                JOIN activity_sign attendance
                  ON attendance.activity_id = a.activity_id
                 AND attendance.student_id = ?
                JOIN club c ON c.club_id = a.club_id
                LEFT JOIN sports_activity_rating rating
                  ON rating.activity_id = a.activity_id
                 AND rating.student_id = attendance.student_id
                WHERE a.status = 3
                  AND rating.activity_id IS NULL
                ORDER BY a.end_time DESC
                """, JdbcRows::map, studentId);
    }

    public void decorateRecord(Map<String, Object> row, String studentId) {
        @SuppressWarnings("unchecked")
        Map<String, Object> activity = (Map<String, Object>) row.get("activity");
        long activityId = ((Number) row.get("activity_id")).longValue();
        boolean eligible = "registration".equals(row.get("record_kind"))
                && "sports".equals(row.get("activity_type"))
                && activity.get("status") instanceof Number activityStatus
                && activityStatus.intValue() == 3
                && isSignedParticipant(activityId, studentId);
        row.put("can_rate", eligible);
        row.put("my_rating", eligible ? myRating(activityId, studentId) : null);
        Map<String, Object> aggregate = activityAggregate(activityId);
        row.put("rating_average", aggregate.get("average_score"));
        row.put("rating_count", aggregate.get("rating_count"));
    }

    private Map<String, Object> findActivity(long activityId) {
        return jdbc.query("""
                SELECT activity_id, club_id, title, status, end_time
                FROM activity WHERE activity_id = ?
                """, JdbcRows::map, activityId).stream().findFirst()
                .orElseThrow(() -> new BusinessException(404, "文体活动不存在"));
    }

    private boolean isSignedParticipant(long activityId, String studentId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM activity_sign
                WHERE activity_id = ? AND student_id = ?
                """, Integer.class, activityId, studentId);
        return count != null && count > 0;
    }

    private Map<String, Object> myRating(long activityId, String studentId) {
        return jdbc.query("""
                SELECT activity_id, student_id, score, rate_time
                FROM sports_activity_rating
                WHERE activity_id = ? AND student_id = ?
                """, JdbcRows::map, activityId, studentId).stream().findFirst()
                .orElse(null);
    }

    private Map<String, Object> activityAggregate(long activityId) {
        return jdbc.query("""
                SELECT COUNT(*) AS rating_count,
                       ROUND(AVG(score), 1) AS average_score
                FROM sports_activity_rating
                WHERE activity_id = ?
                """, JdbcRows::map, activityId).get(0);
    }

    private List<Map<String, Object>> ratingDistribution(long activityId) {
        Map<Integer, Integer> counts = new LinkedHashMap<>();
        for (int score = 1; score <= 5; score++) {
            counts.put(score, 0);
        }
        for (Map<String, Object> row : jdbc.query("""
                SELECT score, COUNT(*) AS count
                FROM sports_activity_rating
                WHERE activity_id = ?
                GROUP BY score
                ORDER BY score
                """, JdbcRows::map, activityId)) {
            counts.put(
                    ((Number) row.get("score")).intValue(),
                    ((Number) row.get("count")).intValue());
        }
        return counts.entrySet().stream()
                .map(entry -> Map.<String, Object>of(
                        "score", entry.getKey(),
                        "count", entry.getValue()))
                .toList();
    }
}
