package cn.ustb.lib.controller;

import cn.ustb.lib.common.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final JdbcTemplate jdbc;
	private final LogService logService;

	public AuthController(JdbcTemplate jdbc, LogService logService) {
		this.jdbc = jdbc;
		this.logService = logService;
	}

	@PostMapping("/login")
	public ApiResponse<CurrentUser> login(@RequestBody Map<String, String> body, HttpServletRequest request) {
		String account = body.getOrDefault("account", "").trim();
		String password = body.getOrDefault("password", "");
		var rows = jdbc.queryForList("SELECT * FROM lib_user WHERE account=?", account);
		boolean ok = false;
		Map<String, Object> user = null;
		if (!rows.isEmpty()) {
			user = rows.get(0);
			String expect = PasswordUtil.hash(String.valueOf(user.get("salt")), password);
			ok = expect.equals(user.get("password_hash")) && ((Number) user.get("status")).intValue() == 1;
		}
		if (!ok) {
			logService.write(new CurrentUser(account, "?", null), 5, account, false, request.getRemoteAddr());
			throw new ApiException(401, "账号或密码错误");
		}
		int userType = ((Number) user.get("user_type")).intValue();
		int isAdmin = ((Number) user.get("is_admin")).intValue();
		String role = isAdmin == 1 ? "admin" : (userType == 2 ? "staff" : "reader");
		String businessId = user.get("bind_id") == null ? account : String.valueOf(user.get("bind_id"));
		jdbc.update("UPDATE lib_user SET last_login=NOW() WHERE user_id=?", user.get("user_id"));
		CurrentUser cu = new CurrentUser(String.valueOf(user.get("user_id")), role, businessId);
		HttpSession session = request.getSession(true);
		request.changeSessionId();
		session.setAttribute(SessionUserService.SESSION_KEY, cu);
		logService.write(cu, 5, account, true, request.getRemoteAddr());
		return ApiResponse.ok(cu);
	}

	@GetMapping("/me")
	public ApiResponse<Map<String, Object>> me() {
		CurrentUser cu = Authz.require();
		Map<String, Object> row = jdbc.queryForMap(
				"""
				SELECT u.account, u.user_name, u.user_type, u.is_admin, u.bind_id,
				       CASE WHEN u.user_type=2 THEN 'librarian'
				            WHEN EXISTS (SELECT 1 FROM lib_reader r WHERE r.emp_id=u.bind_id) THEN 'employee'
				            WHEN EXISTS (SELECT 1 FROM lib_reader r WHERE r.student_id=u.bind_id) THEN 'student'
				            ELSE 'reader' END AS identity_type
				FROM lib_user u WHERE u.user_id=?
				""",
				cu.userId());
		return ApiResponse.ok(Map.of("user", cu, "profile", row));
	}

	@PostMapping("/logout")
	public ApiResponse<Void> logout(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
		return ApiResponse.ok(null);
	}
}
