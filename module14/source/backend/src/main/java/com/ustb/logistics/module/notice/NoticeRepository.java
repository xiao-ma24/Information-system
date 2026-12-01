package com.ustb.logistics.module.notice;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Repository
public class NoticeRepository {

    private static final String BASE_SELECT = """
            SELECT n.notice_id, n.title, n.notice_type, n.content_file_id,
                   f.file_name, f.file_path, f.file_type, f.file_size,
                   n.publisher_id, p.name AS publisher_name,
                   n.published_at, n.reviewer_id, rp.name AS reviewer_name,
                   n.reviewed_at, n.review_opinion, n.notice_status
              FROM lg_notice n
              LEFT JOIN lg_file_index f ON f.file_id = n.content_file_id
              JOIN lg_person p ON p.person_id = n.publisher_id
              LEFT JOIN lg_person rp ON rp.person_id = n.reviewer_id
            """;

    private final JdbcTemplate jdbc;

    public NoticeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Cond(String where, List<Object> args) {
    }

    private Cond cond(Integer status, String type, Boolean publishedOnly,
                      String dateFrom, String dateTo) {
        StringBuilder w = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (publishedOnly != null && publishedOnly) {
            w.append(" AND n.notice_status = 2");
        } else if (status != null) {
            w.append(" AND n.notice_status = ?");
            args.add(status);
        }
        if (type != null && !type.isBlank()) {
            w.append(" AND n.notice_type = ?");
            args.add(type);
        }
        // 公告没有创建时间字段，用「发布时间 / 审核时间」作为时间轴
        if (dateFrom != null && !dateFrom.isBlank()) {
            w.append(" AND DATE(IFNULL(n.published_at, n.reviewed_at)) >= ?");
            args.add(dateFrom);
        }
        if (dateTo != null && !dateTo.isBlank()) {
            w.append(" AND DATE(IFNULL(n.published_at, n.reviewed_at)) <= ?");
            args.add(dateTo);
        }
        return new Cond(w.toString(), args);
    }

    public List<Map<String, Object>> list(Integer status, String type, Boolean publishedOnly,
                                          String dateFrom, String dateTo) {
        Cond c = cond(status, type, publishedOnly, dateFrom, dateTo);
        return jdbc.queryForList(BASE_SELECT + c.where()
                + " ORDER BY IFNULL(n.published_at, n.reviewed_at) DESC, n.notice_id DESC",
                c.args().toArray());
    }

    public Map<String, Object> findById(Long id) {
        List<Map<String, Object>> list = jdbc.queryForList(BASE_SELECT + " WHERE n.notice_id = ?", id);
        return list.isEmpty() ? null : list.get(0);
    }

    public Long insert(String title, String type, Long fileId, Long publisherId) {
        jdbc.update("""
                        INSERT INTO lg_notice
                            (title, notice_type, content_file_id, publisher_id, notice_status)
                        VALUES (?, ?, ?, ?, 0)
                        """, title, type, fileId, publisherId);
        return jdbc.queryForObject("SELECT MAX(notice_id) FROM lg_notice", Long.class);
    }

    public void update(Long id, String title, String type, Long fileId) {
        jdbc.update("UPDATE lg_notice SET title = ?, notice_type = ?, content_file_id = ? WHERE notice_id = ? AND notice_status IN (0, 3)", title, type, fileId, id);
    }

    public void submit(Long id) {
        jdbc.update("UPDATE lg_notice SET notice_status = 1 WHERE notice_id = ?", id);
    }

    public void review(Long id, Long reviewerId, boolean pass, String opinion) {
        if (pass) {
            jdbc.update("""
                    UPDATE lg_notice
                       SET notice_status = 2, reviewer_id = ?, reviewed_at = CURRENT_TIMESTAMP,
                           review_opinion = ?, published_at = CURRENT_TIMESTAMP
                     WHERE notice_id = ?
                    """, reviewerId, opinion, id);
        } else {
            jdbc.update("""
                    UPDATE lg_notice
                       SET notice_status = 3, reviewer_id = ?, reviewed_at = CURRENT_TIMESTAMP,
                           review_opinion = ?
                     WHERE notice_id = ?
                    """, reviewerId, opinion, id);
        }
    }

    public void withdraw(Long id) {
        jdbc.update("UPDATE lg_notice SET notice_status = 4 WHERE notice_id = ?", id);
    }

    public void delete(Long id) {
        jdbc.update("DELETE FROM lg_notice WHERE notice_id = ?", id);
    }

    /** 可选正文文件（公告用文本类） */
    public List<Map<String, Object>> availableFiles() {
        return jdbc.queryForList("""
                SELECT file_id, file_name, file_path, file_type, file_size
                  FROM lg_file_index
                 ORDER BY file_id
                """);
    }

    public Map<String, Object> statistics() {
        return jdbc.queryForMap("""
                SELECT SUM(notice_status = 0) AS draft,
                       SUM(notice_status = 1) AS pending,
                       SUM(notice_status = 2) AS published,
                       SUM(notice_status = 3) AS rejected,
                       SUM(notice_status = 4) AS withdrawn
                  FROM lg_notice
                """);
    }
}
