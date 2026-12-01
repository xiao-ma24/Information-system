package com.campus.club.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campus.club.common.BusinessException;
import com.campus.club.common.CurrentUser;

@Service
public class HobbyService {

    public static final int MAX_TAGS = 5;

    private static final List<Map<String, Object>> OPTIONS = List.of(
            option("volunteer", "公益志愿", "社区服务、志愿行动与公益项目"),
            option("sports", "运动健身", "跑步、球类、飞盘与户外挑战"),
            option("photography", "摄影影像", "校园摄影、影像创作与主题外拍"),
            option("reading", "阅读写作", "阅读分享、文学创作与作品交流"),
            option("music_dance", "音乐舞蹈", "音乐、舞蹈、演出与舞台表达"),
            option("technology", "学术科技", "科技实践、编程、竞赛与知识分享"),
            option("entrepreneurship", "创新创业", "创新项目、创业实践与商业探索"),
            option("environment", "环保行动", "低碳生活、旧物回收与生态实践"),
            option("social", "社交实践", "校园交流、公共表达与社群协作"),
            option("civic", "思政实践", "主题宣讲、文明引导与社会观察"));

    private static final Set<String> ALLOWED_TAGS = OPTIONS.stream()
            .map(option -> String.valueOf(option.get("code")))
            .collect(java.util.stream.Collectors.toUnmodifiableSet());

    private final JdbcTemplate jdbc;

    public HobbyService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> profile() {
        CurrentUser.User user = CurrentUser.get();
        requireStudent(user);
        return profileFor(user.studentId());
    }

    public List<String> tagsFor(String studentId) {
        return jdbc.queryForList("""
                SELECT tag_code FROM user_hobby_tag
                WHERE user_id = ?
                ORDER BY sort_no, tag_code
                """, String.class, studentId);
    }

    @Transactional
    public Map<String, Object> save(Map<String, Object> body) {
        CurrentUser.User user = CurrentUser.get();
        requireStudent(user);
        Object rawTags = body.get("tags");
        if (!(rawTags instanceof List<?> values)) {
            throw new BusinessException(400, "请选择兴趣标签");
        }
        LinkedHashSet<String> uniqueTags = new LinkedHashSet<>();
        for (Object value : values) {
            if (value != null) {
                String tag = String.valueOf(value).trim();
                if (!tag.isEmpty()) {
                    uniqueTags.add(tag);
                }
            }
        }
        if (uniqueTags.isEmpty()) {
            throw new BusinessException(400, "请至少选择 1 个兴趣标签");
        }
        if (uniqueTags.size() > MAX_TAGS) {
            throw new BusinessException(400, "最多选择 " + MAX_TAGS + " 个兴趣标签");
        }
        List<String> invalid = uniqueTags.stream()
                .filter(tag -> !ALLOWED_TAGS.contains(tag))
                .toList();
        if (!invalid.isEmpty()) {
            throw new BusinessException(400, "存在无效的兴趣标签：" + String.join("、", invalid));
        }

        jdbc.update("DELETE FROM user_hobby_tag WHERE user_id = ?", user.studentId());
        List<String> tags = new ArrayList<>(uniqueTags);
        for (int index = 0; index < tags.size(); index++) {
            jdbc.update("""
                    INSERT INTO user_hobby_tag (user_id, tag_code, sort_no)
                    VALUES (?, ?, ?)
                    """, user.studentId(), tags.get(index), index + 1);
        }
        return profileFor(user.studentId());
    }

    private Map<String, Object> profileFor(String studentId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tags", tagsFor(studentId));
        result.put("options", OPTIONS);
        result.put("max_selections", MAX_TAGS);
        return result;
    }

    private void requireStudent(CurrentUser.User user) {
        if (user.roleCode() == 3) {
            throw new BusinessException(403, "团委管理员无需设置兴趣标签");
        }
    }

    private static Map<String, Object> option(
            String code,
            String label,
            String description) {
        Map<String, Object> option = new LinkedHashMap<>();
        option.put("code", code);
        option.put("label", label);
        option.put("description", description);
        return option;
    }
}
