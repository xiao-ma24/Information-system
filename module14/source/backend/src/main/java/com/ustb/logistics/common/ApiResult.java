package com.ustb.logistics.common;

/**
 * 统一返回格式：{ code, message, data, timestamp }
 * code = 0 表示成功，非 0 表示失败。
 */
public record ApiResult<T>(int code, String message, T data, long timestamp) {

    public static <T> ApiResult<T> ok(T data) {
        return new ApiResult<>(0, "ok", data, System.currentTimeMillis());
    }

    public static ApiResult<Void> ok() {
        return ok(null);
    }

    public static <T> ApiResult<T> fail(int code, String message) {
        return new ApiResult<>(code, message, null, System.currentTimeMillis());
    }
}
