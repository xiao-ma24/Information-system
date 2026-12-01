package cn.ustb.lib.service;

import cn.ustb.lib.common.ApiException;
import cn.ustb.lib.common.CurrentUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** 角色功能权限开关；admin 恒有全部权限，未建表的环境保持旧行为 */
@Service
public class PermService {

	private final JdbcTemplate jdbc;
	private volatile Boolean tablePresent;

	public PermService(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public void require(CurrentUser cu, String key) {
		if (cu == null) throw new ApiException(401, "未登录");
		if ("admin".equals(cu.role())) return;
		if (tablePresent == null) {
			Integer n = jdbc.queryForObject(
					"SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='lib_role_perm'",
					Integer.class);
			tablePresent = n != null && n > 0;
		}
		if (!tablePresent) return;
		var rows = jdbc.queryForList("SELECT enabled FROM lib_role_perm WHERE role=? AND perm_key=?", cu.role(), key);
		if (!rows.isEmpty() && ((Number) rows.get(0).get("enabled")).intValue() == 0) {
			throw new ApiException(403, "该操作的角色权限已关闭");
		}
	}
}
