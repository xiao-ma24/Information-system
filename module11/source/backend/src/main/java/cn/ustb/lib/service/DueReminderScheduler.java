package cn.ustb.lib.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** 到期/超期站内提醒；msg_no 按 前缀+日期+借阅ID 生成，重复执行不重复发送 */
@Component
@ConditionalOnProperty(name = "app.due-reminder.enabled", havingValue = "true", matchIfMissing = true)
public class DueReminderScheduler {

	private static final Logger log = LoggerFactory.getLogger(DueReminderScheduler.class);
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
	private final JdbcTemplate jdbc;

	public DueReminderScheduler(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	@Scheduled(cron = "${app.due-reminder.cron:0 0 8 * * *}")
	public void run() {
		try {
			String day = LocalDate.now().format(DAY);
			jdbc.update("UPDATE lib_borrow SET borrow_status=2 WHERE borrow_status=0 AND due_date < CURDATE()");
			var due = jdbc.queryForList("""
					SELECT borrow_id, reader_id, borrow_no, due_date FROM lib_borrow
					WHERE borrow_status IN (0,2) AND due_date BETWEEN CURDATE() AND CURDATE()+INTERVAL 3 DAY
					""");
			for (var r : due) {
				send("DQ" + day + r.get("borrow_id"), ((Number) r.get("reader_id")).longValue(),
						"您借阅的图书（单号 " + r.get("borrow_no") + "）将于 " + r.get("due_date") + " 到期，请及时归还或续借");
			}
			var overdue = jdbc.queryForList("""
					SELECT borrow_id, reader_id, borrow_no, due_date FROM lib_borrow
					WHERE borrow_status=2 AND due_date < CURDATE()
					""");
			for (var r : overdue) {
				send("CQ" + day + r.get("borrow_id"), ((Number) r.get("reader_id")).longValue(),
						"您借阅的图书（单号 " + r.get("borrow_no") + "）已超期（应还 " + r.get("due_date") + "），请尽快归还，超期将按规则计罚款");
			}
		} catch (Exception e) {
			log.error("Due reminder sweep failed", e);
		}
	}

	private void send(String msgNo, long readerId, String content) {
		jdbc.update("INSERT IGNORE INTO lib_message(msg_no, reader_id, msg_type, content, send_time, read_status) VALUES (?,?,1,?,NOW(),0)",
				msgNo, readerId, content);
	}
}
