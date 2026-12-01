package cn.ustb.lib.common;

public final class SessionHolder {

	private static CurrentUserService service;

	private SessionHolder() {
	}

	static void init(CurrentUserService s) {
		service = s;
	}

	public static CurrentUser user() {
		return service == null ? null : service.current();
	}
}

@org.springframework.stereotype.Component
class SessionHolderInitializer {

	SessionHolderInitializer(CurrentUserService service) {
		SessionHolder.init(service);
	}
}
