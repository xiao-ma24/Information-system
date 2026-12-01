package cn.ustb.lib.common;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class LogService {

	private final JdbcTemplate jdbc;

	public LogService(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** op_type: 1 add 2 update 3 delete 4 export 5 login */
	public void write(CurrentUser user, int opType, String bizNo, boolean ok, String ip) {
		jdbc.update("INSERT INTO lib_op_log(op_account, op_type, op_time, op_result, op_ip, biz_no) VALUES (?,?,NOW(),?,?,?)",
				user == null ? "anonymous" : user.userId(), opType, ok ? 1 : 0, ip, bizNo);
	}
}
