package cn.ustb.lib.service;

import cn.ustb.lib.common.ApiException;
import cn.ustb.lib.common.SeqUtil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class ReservationHoldService {
    private static final Logger log = LoggerFactory.getLogger(ReservationHoldService.class);
    private final JdbcTemplate jdbc;

    public ReservationHoldService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void requireSchema() {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema=DATABASE() AND table_name='lib_reserve' AND column_name='hold_barcode'
                """, Integer.class);
        if (count == null || count == 0) throw new ApiException(409, "预约保留功能需先由管理员完成数据库迁移");
    }

    public void lockBook(long bookId) {
        if (jdbc.queryForList("SELECT book_id FROM lib_book WHERE book_id=? FOR UPDATE", bookId).isEmpty())
            throw new ApiException(404, "书目不存在");
    }

    public void allocate(long bookId, String barcode) {
        var queue = jdbc.queryForList("""
                SELECT reserve_id, reader_id FROM lib_reserve WHERE book_id=? AND reserve_status=0
                ORDER BY reserve_date, reserve_id LIMIT 1 FOR UPDATE
                """, bookId);
        if (queue.isEmpty()) {
            jdbc.update("UPDATE lib_book_item SET book_status='0' WHERE barcode=?", barcode);
            return;
        }
        jdbc.update("UPDATE lib_book_item SET book_status='2' WHERE barcode=?", barcode);
        jdbc.update("UPDATE lib_reserve SET reserve_status=1, hold_barcode=?, hold_until=NOW()+INTERVAL 3 DAY WHERE reserve_id=?",
                barcode, queue.get(0).get("reserve_id"));
        try {
            String no = SeqUtil.no(jdbc, "lib_message", "msg_no", "XX");
            jdbc.update("INSERT INTO lib_message(msg_no,reader_id,msg_type,content,send_time,read_status) VALUES (?,?,2,?,NOW(),0)",
                    no, queue.get(0).get("reader_id"), "预约图书已到馆，副本 " + barcode + " 已保留三天，请及时借阅");
        } catch (Exception e) { log.warn("Reservation notification failed for {}", queue.get(0).get("reserve_id"), e); }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void expireForBook(long bookId) {
        requireSchema();
        lockBook(bookId);
        var expired = jdbc.queryForList("""
                SELECT reserve_id, hold_barcode FROM lib_reserve
                WHERE book_id=? AND reserve_status=1 AND hold_barcode IS NOT NULL AND hold_until<=NOW()
                ORDER BY reserve_id FOR UPDATE
                """, bookId);
        for (var r : expired) {
            jdbc.update("UPDATE lib_reserve SET reserve_status=3 WHERE reserve_id=?", r.get("reserve_id"));
            allocate(bookId, String.valueOf(r.get("hold_barcode")));
        }
    }

    public Long bookForBarcode(String barcode) {
        var rows = jdbc.queryForList("SELECT b.book_id FROM lib_book b JOIN lib_book_item i ON i.isbn=b.isbn WHERE i.barcode=?", Long.class, barcode);
        return rows.isEmpty() ? null : rows.get(0);
    }
}
