package cn.ustb.lib.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class SessionUserService implements CurrentUserService {

	public static final String SESSION_KEY = "lib_user";

	@Override
	public CurrentUser current() {
		ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
		if (attrs == null) {
			return null;
		}
		HttpServletRequest request = attrs.getRequest();
		HttpSession session = request.getSession(false);
		if (session == null) {
			return null;
		}
		return (CurrentUser) session.getAttribute(SESSION_KEY);
	}
}
