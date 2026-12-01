package com.ustb.asset.common.auth;

/**
 * 当前登录用户上下文
 * <p>
 * 用 ThreadLocal 保存当前请求的登录用户，由登录拦截器写入、请求结束时清理。
 * Service 层通过 {@link #get()} 获取当前用户，实现数据隔离。
 */
public final class LoginContext {

    private static final ThreadLocal<LoginUserInfo> HOLDER = new ThreadLocal<>();

    private LoginContext() {
    }

    public static void set(LoginUserInfo user) {
        HOLDER.set(user);
    }

    public static LoginUserInfo get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }

    /** 是否已登录 */
    public static boolean isLogin() {
        return HOLDER.get() != null;
    }

    /** 当前用户工号，未登录返回 null */
    public static String currentEmpId() {
        LoginUserInfo u = HOLDER.get();
        return u == null ? null : u.empId();
    }

    /** 当前用户是否为管理人员（能审核） */
    public static boolean isManager() {
        LoginUserInfo u = HOLDER.get();
        return u != null && u.isManager();
    }
}