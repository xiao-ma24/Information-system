package com.campus.club;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("standalone")
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class ClubManagementApplicationTests {

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void contextLoadsAndIdentityFlowWorks() throws Exception {
        HttpClient client = HttpClient.newHttpClient();

        HttpRequest health = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/health"))
                .GET()
                .build();
        HttpResponse<String> healthResponse =
                client.send(health, HttpResponse.BodyHandlers.ofString());
        assertThat(healthResponse.statusCode()).isEqualTo(200);
        assertThat(healthResponse.body()).contains("\"status\":\"UP\"");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = DATABASE()
                  AND table_type = 'BASE TABLE'
                  AND table_name <> 'club_user_profile'
                """, Integer.class)).isEqualTo(17);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = DATABASE()
                  AND table_name IN (
                    'user_hobby_tag',
                    'sports_activity_rating',
                    'volunteer_hour_like',
                    'activity_plaza_post',
                    'activity_plaza_post_image',
                    'activity_plaza_post_like',
                    'activity_plaza_reply'
                  )
                """, Integer.class)).isEqualTo(7);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.referential_constraints
                WHERE constraint_schema = DATABASE()
                  AND table_name IN (
                    'activity_plaza_post_image',
                    'activity_plaza_post_like',
                    'activity_plaza_reply'
                  )
                """, Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE()
                  AND table_name = 'activity'
                  AND column_name = 'budget_amount'
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.referential_constraints
                WHERE constraint_schema = DATABASE()
                  AND table_name = 'sports_activity_rating'
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.table_constraints
                WHERE constraint_schema = DATABASE()
                  AND table_name = 'sports_activity_rating'
                  AND constraint_type = 'CHECK'
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.referential_constraints
                WHERE constraint_schema = DATABASE()
                  AND table_name = 'volunteer_hour_like'
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.table_constraints
                WHERE constraint_schema = DATABASE()
                  AND table_name = 'volunteer_hour_like'
                  AND constraint_type = 'CHECK'
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE()
                  AND table_name = 'club_assessment'
                  AND column_name IN (
                    'participating_member_count',
                    'participation_rate',
                    'activity_rating',
                    'rating_count',
                    'admin_score',
                    'formula_version'
                  )
                """, Integer.class)).isEqualTo(6);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = DATABASE()
                  AND table_name IN ('student', 'student_hobby_tag', 'student_hour_summary')
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE()
                  AND table_name IN (
                    SELECT table_name FROM information_schema.tables
                    WHERE table_schema = DATABASE()
                      AND table_type = 'BASE TABLE'
                  )
                  AND TRIM(column_comment) = ''
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.table_constraints
                WHERE constraint_schema = DATABASE()
                  AND table_name = 'club_assessment'
                  AND constraint_name = 'chk_assessment_admin_score'
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE()
                  AND table_name = 'club_member'
                  AND column_name IN (
                    'application_reason',
                    'applicant_hobbies',
                    'relevant_experience',
                    'apply_time',
                    'review_time',
                    'review_opinion'
                  )
                """, Integer.class)).isEqualTo(6);

        HttpRequest select = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/auth/select"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"student_id\":\"U202641903\"}"))
                .build();
        HttpResponse<String> selectResponse =
                client.send(select, HttpResponse.BodyHandlers.ofString());
        assertThat(selectResponse.statusCode()).isEqualTo(200);
        assertThat(selectResponse.body()).contains("许安然");
        assertThat(selectResponse.body()).contains("\"hobby_tags\"");
        assertThat(selectResponse.body()).contains("\"identity_type\":\"student\"");

        HttpRequest hobbies = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/hobbies"))
                .header("X-Student-Id", "U202641903")
                .GET()
                .build();
        HttpResponse<String> hobbiesResponse =
                client.send(hobbies, HttpResponse.BodyHandlers.ofString());
        assertThat(hobbiesResponse.statusCode()).isEqualTo(200);
        assertThat(hobbiesResponse.body()).contains("\"max_selections\":5");

        HttpRequest invalidHobbies = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/hobbies"))
                .header("Content-Type", "application/json")
                .header("X-Student-Id", "U202641903")
                .PUT(HttpRequest.BodyPublishers.ofString(
                        "{\"tags\":[\"invalid-hobby\"]}"))
                .build();
        HttpResponse<String> invalidHobbiesResponse =
                client.send(invalidHobbies, HttpResponse.BodyHandlers.ofString());
        assertThat(invalidHobbiesResponse.statusCode()).isEqualTo(400);
        assertThat(invalidHobbiesResponse.body()).contains("无效的兴趣标签");

        HttpRequest dashboard = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/dashboard"))
                .header("X-Student-Id", "U202641903")
                .GET()
                .build();
        HttpResponse<String> dashboardResponse =
                client.send(dashboard, HttpResponse.BodyHandlers.ofString());
        assertThat(dashboardResponse.statusCode()).isEqualTo(200);
        assertThat(dashboardResponse.body()).contains("已加入社团");

        HttpRequest teacher = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/auth/select"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"student_id\":\"E202500155\"}"))
                .build();
        HttpResponse<String> teacherResponse =
                client.send(teacher, HttpResponse.BodyHandlers.ofString());
        assertThat(teacherResponse.statusCode()).isEqualTo(200);
        assertThat(teacherResponse.body()).contains("骆允棠");
        assertThat(teacherResponse.body()).contains("\"identity_type\":\"teacher\"");

        HttpRequest ranking = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/volunteer-hours/ranking"))
                .header("X-Student-Id", "U202641903")
                .GET()
                .build();
        HttpResponse<String> rankingResponse =
                client.send(ranking, HttpResponse.BodyHandlers.ofString());
        assertThat(rankingResponse.statusCode()).isEqualTo(200);
        assertThat(rankingResponse.body()).contains("许安然");
        assertThat(rankingResponse.body()).contains("刘欣然");
        assertThat(rankingResponse.body()).doesNotContain("骆允棠");

        HttpRequest activities = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/activities"))
                .header("X-Student-Id", "U202641903")
                .GET()
                .build();
        HttpResponse<String> activitiesResponse =
                client.send(activities, HttpResponse.BodyHandlers.ofString());
        assertThat(activitiesResponse.statusCode()).isEqualTo(200);
        assertThat(activitiesResponse.body()).contains("\"activity_id\":1001");

        HttpRequest activityRecords = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/activity-records/mine"))
                .header("X-Student-Id", "U202641903")
                .GET()
                .build();
        HttpResponse<String> activityRecordsResponse =
                client.send(activityRecords, HttpResponse.BodyHandlers.ofString());
        assertThat(activityRecordsResponse.statusCode()).isEqualTo(200);
        assertThat(activityRecordsResponse.body()).contains("\"activity_id\":2005");
        assertThat(activityRecordsResponse.body()).contains("\"record_kind\":\"organized\"");

        verifyActivityDiscussionFlow(client);
    }

    private void verifyActivityDiscussionFlow(HttpClient client) throws Exception {
        long postId = 0;
        try {
            String testTitle = "自动测试讨论帖";
            HttpRequest create = HttpRequest.newBuilder(
                    URI.create("http://127.0.0.1:" + port + "/api/activity-plaza/posts"))
                    .header("Content-Type", "application/json")
                    .header("X-Student-Id", "U202641903")
                    .POST(HttpRequest.BodyPublishers.ofString("""
                            {
                              "title": "%s",
                              "content": "用于验证发帖、图片、点赞、回复与管理删除。",
                              "images": [{
                                "file_name": "pixel.png",
                                "content_type": "image/png",
                                "data_base64": "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAusB9Y9Zl5sAAAAASUVORK5CYII="
                              }]
                            }
                            """.formatted(testTitle)))
                    .build();
            HttpResponse<String> createResponse =
                    client.send(create, HttpResponse.BodyHandlers.ofString());
            assertThat(createResponse.statusCode()).isEqualTo(200);
            assertThat(createResponse.body()).contains(testTitle);
            assertThat(createResponse.body()).contains("\"images\":[");
            postId = field(createResponse.body(), "post_id");

            long imageId = field(createResponse.body(), "image_id");
            HttpRequest image = HttpRequest.newBuilder(
                    URI.create("http://127.0.0.1:" + port
                            + "/api/activity-plaza/images/" + imageId))
                    .GET()
                    .build();
            HttpResponse<byte[]> imageResponse =
                    client.send(image, HttpResponse.BodyHandlers.ofByteArray());
            assertThat(imageResponse.statusCode()).isEqualTo(200);
            assertThat(imageResponse.body().length).isGreaterThan(0);

            HttpRequest selfLike = HttpRequest.newBuilder(
                    URI.create("http://127.0.0.1:" + port
                            + "/api/activity-plaza/posts/" + postId + "/likes"))
                    .header("X-Student-Id", "U202641903")
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build();
            HttpResponse<String> selfLikeResponse =
                    client.send(selfLike, HttpResponse.BodyHandlers.ofString());
            assertThat(selfLikeResponse.statusCode()).isEqualTo(400);

            HttpRequest like = HttpRequest.newBuilder(
                    URI.create("http://127.0.0.1:" + port
                            + "/api/activity-plaza/posts/" + postId + "/likes"))
                    .header("X-Student-Id", "U202541802")
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build();
            HttpResponse<String> likeResponse =
                    client.send(like, HttpResponse.BodyHandlers.ofString());
            assertThat(likeResponse.statusCode()).isEqualTo(200);
            assertThat(likeResponse.body()).contains("\"liked\":true");

            HttpRequest reply = HttpRequest.newBuilder(
                    URI.create("http://127.0.0.1:" + port
                            + "/api/activity-plaza/posts/" + postId + "/replies"))
                    .header("Content-Type", "application/json")
                    .header("X-Student-Id", "U202541802")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "{\"content\":\"自动测试回复\"}"))
                    .build();
            HttpResponse<String> replyResponse =
                    client.send(reply, HttpResponse.BodyHandlers.ofString());
            assertThat(replyResponse.statusCode()).isEqualTo(200);
            assertThat(replyResponse.body()).contains("自动测试回复");
            long replyId = field(replyResponse.body(), "reply_id");

            HttpRequest deleteReply = HttpRequest.newBuilder(
                    URI.create("http://127.0.0.1:" + port
                            + "/api/activity-plaza/posts/" + postId
                            + "/replies/" + replyId))
                    .header("X-Student-Id", "E202500155")
                    .DELETE()
                    .build();
            HttpResponse<String> deleteReplyResponse =
                    client.send(deleteReply, HttpResponse.BodyHandlers.ofString());
            assertThat(deleteReplyResponse.statusCode()).isEqualTo(200);

            HttpRequest deletePost = HttpRequest.newBuilder(
                    URI.create("http://127.0.0.1:" + port
                            + "/api/activity-plaza/posts/" + postId))
                    .header("X-Student-Id", "E202500155")
                    .DELETE()
                    .build();
            HttpResponse<String> deletePostResponse =
                    client.send(deletePost, HttpResponse.BodyHandlers.ofString());
            assertThat(deletePostResponse.statusCode()).isEqualTo(200);
            postId = 0;

            HttpRequest posts = HttpRequest.newBuilder(
                    URI.create("http://127.0.0.1:" + port + "/api/activity-plaza/posts"))
                    .header("X-Student-Id", "E202500155")
                    .GET()
                    .build();
            HttpResponse<String> postsResponse =
                    client.send(posts, HttpResponse.BodyHandlers.ofString());
            assertThat(postsResponse.statusCode()).isEqualTo(200);
            assertThat(postsResponse.body()).doesNotContain(testTitle);
        } finally {
            if (postId > 0) {
                HttpRequest cleanup = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + port
                                + "/api/activity-plaza/posts/" + postId))
                        .header("X-Student-Id", "E202500155")
                        .DELETE()
                        .build();
                client.send(cleanup, HttpResponse.BodyHandlers.ofString());
            }
        }
    }

    private static long field(String body, String name) {
        Matcher matcher = Pattern.compile(
                "\"" + Pattern.quote(name) + "\":(\\d+)").matcher(body);
        assertThat(matcher.find()).isTrue();
        return Long.parseLong(matcher.group(1));
    }
}
