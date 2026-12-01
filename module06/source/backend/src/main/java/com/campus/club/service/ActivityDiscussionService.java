package com.campus.club.service;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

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
public class ActivityDiscussionService {

    private static final int MAX_IMAGES = 3;
    private static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg", "image/png", "image/gif", "image/webp");

    private final JdbcTemplate jdbc;
    private final UserService userService;

    public ActivityDiscussionService(JdbcTemplate jdbc, UserService userService) {
        this.jdbc = jdbc;
        this.userService = userService;
    }

    public List<Map<String, Object>> listPosts() {
        CurrentUser.User user = CurrentUser.get();
        List<Map<String, Object>> posts = jdbc.query("""
                SELECT p.post_id, p.student_id,
                       p.title, p.content, p.create_time,
                       (SELECT COUNT(*) FROM activity_plaza_post_like l
                        WHERE l.post_id = p.post_id) AS like_count,
                       (SELECT COUNT(*) FROM activity_plaza_reply r
                        WHERE r.post_id = p.post_id) AS reply_count,
                       EXISTS(
                           SELECT 1 FROM activity_plaza_post_like mine
                           WHERE mine.post_id = p.post_id AND mine.student_id = ?
                       ) AS liked_by_me,
                       (p.student_id = ?) AS authored_by_me
                FROM activity_plaza_post p
                ORDER BY p.create_time DESC, p.post_id DESC
                LIMIT 100
                """, JdbcRows::map, user.studentId(), user.studentId());
        if (posts.isEmpty()) {
            return posts;
        }
        posts.forEach(post -> userService.enrich(
                post, "student_id", "student_name", "college_name", null));

        Map<Long, Map<String, Object>> postsById = posts.stream()
                .collect(Collectors.toMap(
                        post -> number(post.get("post_id")).longValue(),
                        post -> post,
                        (left, right) -> left,
                        LinkedHashMap::new));
        String placeholders = placeholders(postsById.size());

        List<Map<String, Object>> images = jdbc.query("""
                SELECT image_id, post_id, file_name, content_type, file_size, sort_no
                FROM activity_plaza_post_image
                WHERE post_id IN (%s)
                ORDER BY post_id, sort_no, image_id
                """.formatted(placeholders), JdbcRows::map,
                postsById.keySet().toArray());
        Map<Long, List<Map<String, Object>>> imagesByPost = new LinkedHashMap<>();
        for (Map<String, Object> image : images) {
            long postId = number(image.get("post_id")).longValue();
            long imageId = number(image.get("image_id")).longValue();
            image.put("image_url", "/api/activity-plaza/images/" + imageId);
            imagesByPost.computeIfAbsent(postId, ignored -> new ArrayList<>()).add(image);
        }

        List<Map<String, Object>> replies = jdbc.query("""
                SELECT r.reply_id, r.post_id, r.student_id,
                       r.content, r.create_time,
                       (r.student_id = ?) AS authored_by_me
                FROM activity_plaza_reply r
                WHERE r.post_id IN (%s)
                ORDER BY r.create_time, r.reply_id
                """.formatted(placeholders), JdbcRows::map,
                prepend(user.studentId(), postsById.keySet().toArray()));
        Map<Long, List<Map<String, Object>>> repliesByPost = new LinkedHashMap<>();
        for (Map<String, Object> reply : replies) {
            userService.enrich(reply, "student_id", "student_name", "college_name", null);
            long postId = number(reply.get("post_id")).longValue();
            repliesByPost.computeIfAbsent(postId, ignored -> new ArrayList<>()).add(reply);
        }

        for (Map.Entry<Long, Map<String, Object>> entry : postsById.entrySet()) {
            Map<String, Object> post = entry.getValue();
            post.put("images", imagesByPost.getOrDefault(entry.getKey(), List.of()));
            post.put("replies", repliesByPost.getOrDefault(entry.getKey(), List.of()));
            post.put("can_like",
                    user.roleCode() == 1 && !Objects.equals(post.get("student_id"), user.studentId()));
            post.put("can_manage", user.roleCode() == 3);
        }
        return posts;
    }

    @Transactional
    public Map<String, Object> createPost(Map<String, Object> body) {
        CurrentUser.User user = CurrentUser.get();
        requireStudent(user);
        String title = JdbcRows.text(body, "title", true);
        String content = JdbcRows.text(body, "content", false);
        if (title.length() > 120) {
            throw new BusinessException("讨论标题不能超过 120 个字符");
        }
        if (content.length() > 1000) {
            throw new BusinessException("讨论正文不能超过 1000 个字符");
        }

        List<ImagePayload> images = parseImages(body.get("images"));
        if (content.isEmpty() && images.isEmpty()) {
            throw new BusinessException("请填写讨论内容或上传至少一张图片");
        }

        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO activity_plaza_post (student_id, title, content)
                    VALUES (?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, user.studentId());
            statement.setString(2, title);
            statement.setString(3, content);
            return statement;
        }, keyHolder);
        Number generatedId = keyHolder.getKey();
        if (generatedId == null) {
            throw new BusinessException(500, "帖子创建失败");
        }
        long postId = generatedId.longValue();

        for (int index = 0; index < images.size(); index++) {
            ImagePayload image = images.get(index);
            jdbc.update("""
                    INSERT INTO activity_plaza_post_image
                        (post_id, file_name, content_type, image_data, file_size, sort_no)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, postId, image.fileName(), image.contentType(),
                    image.data(), image.data().length, index);
        }
        return findPost(postId);
    }

    @Transactional
    public Map<String, Object> toggleLike(long postId) {
        CurrentUser.User user = CurrentUser.get();
        requireStudent(user);
        Map<String, Object> post = requirePost(postId);
        if (Objects.equals(post.get("student_id"), user.studentId())) {
            throw new BusinessException("不能给自己的帖子点赞");
        }

        Integer existing = jdbc.queryForObject("""
                SELECT COUNT(*) FROM activity_plaza_post_like
                WHERE post_id = ? AND student_id = ?
                """, Integer.class, postId, user.studentId());
        boolean liked;
        if (existing != null && existing > 0) {
            jdbc.update("""
                    DELETE FROM activity_plaza_post_like
                    WHERE post_id = ? AND student_id = ?
                    """, postId, user.studentId());
            liked = false;
        } else {
            jdbc.update("""
                    INSERT INTO activity_plaza_post_like (post_id, student_id)
                    VALUES (?, ?)
                    """, postId, user.studentId());
            liked = true;
        }
        Integer likeCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM activity_plaza_post_like WHERE post_id = ?
                """, Integer.class, postId);
        return Map.of(
                "post_id", postId,
                "liked", liked,
                "like_count", likeCount == null ? 0 : likeCount);
    }

    @Transactional
    public Map<String, Object> createReply(long postId, Map<String, Object> body) {
        CurrentUser.User user = CurrentUser.get();
        requireStudent(user);
        requirePost(postId);
        String content = JdbcRows.text(body, "content", true);
        if (content.length() > 500) {
            throw new BusinessException("回复不能超过 500 个字符");
        }

        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO activity_plaza_reply (post_id, student_id, content)
                    VALUES (?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, postId);
            statement.setString(2, user.studentId());
            statement.setString(3, content);
            return statement;
        }, keyHolder);
        Number generatedId = keyHolder.getKey();
        if (generatedId == null) {
            throw new BusinessException(500, "回复发布失败");
        }
        Map<String, Object> reply = jdbc.queryForObject("""
                SELECT r.reply_id, r.post_id, r.student_id,
                       r.content, r.create_time,
                       (r.student_id = ?) AS authored_by_me
                FROM activity_plaza_reply r
                WHERE r.reply_id = ?
                """, JdbcRows::map, user.studentId(), generatedId.longValue());
        userService.enrich(reply, "student_id", "student_name", "college_name", null);
        return reply;
    }

    @Transactional
    public Map<String, Object> deletePost(long postId) {
        requireAdmin();
        int deleted = jdbc.update("DELETE FROM activity_plaza_post WHERE post_id = ?", postId);
        if (deleted == 0) {
            throw new BusinessException(404, "帖子不存在或已删除");
        }
        return Map.of("success", true);
    }

    @Transactional
    public Map<String, Object> deleteReply(long postId, long replyId) {
        requireAdmin();
        int deleted = jdbc.update("""
                DELETE FROM activity_plaza_reply
                WHERE reply_id = ? AND post_id = ?
                """, replyId, postId);
        if (deleted == 0) {
            throw new BusinessException(404, "回复不存在或已删除");
        }
        return Map.of("success", true);
    }

    public PostImage image(long imageId) {
        List<PostImage> images = jdbc.query("""
                SELECT image_data, content_type
                FROM activity_plaza_post_image
                WHERE image_id = ?
                """, (rs, rowNum) -> new PostImage(
                        rs.getBytes("image_data"),
                        rs.getString("content_type")), imageId);
        if (images.isEmpty()) {
            throw new BusinessException(404, "图片不存在或已删除");
        }
        return images.get(0);
    }

    private Map<String, Object> findPost(long postId) {
        return listPosts().stream()
                .filter(post -> number(post.get("post_id")).longValue() == postId)
                .findFirst()
                .orElseThrow(() -> new BusinessException(404, "帖子不存在或已删除"));
    }

    private Map<String, Object> requirePost(long postId) {
        List<Map<String, Object>> posts = jdbc.query("""
                SELECT post_id, student_id FROM activity_plaza_post WHERE post_id = ?
                """, JdbcRows::map, postId);
        if (posts.isEmpty()) {
            throw new BusinessException(404, "帖子不存在或已删除");
        }
        return posts.get(0);
    }

    private List<ImagePayload> parseImages(Object rawImages) {
        if (!(rawImages instanceof List<?> imageList) || imageList.isEmpty()) {
            return List.of();
        }
        if (imageList.size() > MAX_IMAGES) {
            throw new BusinessException("每篇帖子最多上传 3 张图片");
        }
        List<ImagePayload> images = new ArrayList<>();
        for (Object rawImage : imageList) {
            if (!(rawImage instanceof Map<?, ?> imageMap)) {
                throw new BusinessException("图片参数格式不正确");
            }
            String fileName = cleanFileName(textValue(imageMap.get("file_name")));
            String contentType = textValue(imageMap.get("content_type")).toLowerCase(Locale.ROOT);
            if (!ALLOWED_IMAGE_TYPES.contains(contentType)) {
                throw new BusinessException("仅支持 JPG、PNG、GIF 或 WebP 图片");
            }
            String encoded = textValue(imageMap.get("data_base64"));
            int comma = encoded.indexOf(',');
            if (encoded.startsWith("data:") && comma >= 0) {
                encoded = encoded.substring(comma + 1);
            }
            byte[] data;
            try {
                data = Base64.getDecoder().decode(encoded);
            } catch (IllegalArgumentException error) {
                throw new BusinessException("图片数据格式不正确");
            }
            if (data.length == 0) {
                throw new BusinessException("不能上传空图片");
            }
            if (data.length > MAX_IMAGE_BYTES) {
                throw new BusinessException("单张图片不能超过 5MB");
            }
            images.add(new ImagePayload(fileName, contentType, data));
        }
        return images;
    }

    private static String textValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private static String cleanFileName(String fileName) {
        String cleaned = fileName.replaceAll("[\\\\/\\r\\n]", "_").trim();
        if (cleaned.isEmpty()) {
            cleaned = "image";
        }
        return cleaned.length() > 255 ? cleaned.substring(0, 255) : cleaned;
    }

    private static String placeholders(int size) {
        if (size <= 0) {
            throw new IllegalArgumentException("至少需要一条帖子");
        }
        return String.join(",", java.util.Collections.nCopies(size, "?"));
    }

    private static Object[] prepend(Object first, Object[] values) {
        Object[] result = new Object[values.length + 1];
        result[0] = first;
        System.arraycopy(values, 0, result, 1, values.length);
        return result;
    }

    private static Number number(Object value) {
        if (!(value instanceof Number number)) {
            throw new IllegalStateException("数值字段格式不正确");
        }
        return number;
    }

    private static void requireStudent(CurrentUser.User user) {
        if (user.roleCode() != 1) {
            throw new BusinessException(403, "仅学生可以发帖、点赞或回复");
        }
    }

    private static void requireAdmin() {
        if (CurrentUser.get().roleCode() != 3) {
            throw new BusinessException(403, "仅团委管理员可以删除讨论内容");
        }
    }

    private record ImagePayload(String fileName, String contentType, byte[] data) {
    }

    public record PostImage(byte[] data, String contentType) {
    }
}
