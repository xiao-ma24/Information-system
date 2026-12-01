package cn.ustb.lib.common;

public final class Authz {

	private Authz() {
	}

	public static CurrentUser require(String... roles) {
		CurrentUser user = SessionHolder.user();
		if (user == null) {
			throw new ApiException(401, "未登录");
		}
		if (roles.length > 0 && java.util.Arrays.stream(roles).noneMatch(r -> r.equals(user.role()))) {
			throw new ApiException(403, "无权限");
		}
		return user;
	}
}
