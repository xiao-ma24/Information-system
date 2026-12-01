package com.campus.club.common;

public final class CurrentUser {

    public record User(
            String studentId,
            String studentName,
            String collegeName,
            String phone,
            int roleCode,
            String identityType) {
    }

    private static final ThreadLocal<User> HOLDER = new ThreadLocal<>();

    private CurrentUser() {
    }

    public static void set(User user) {
        HOLDER.set(user);
    }

    public static User get() {
        User user = getOrNull();
        if (user == null) {
            throw new BusinessException(401, "登录状态已失效，请重新登录");
        }
        return user;
    }

    public static User getOrNull() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
