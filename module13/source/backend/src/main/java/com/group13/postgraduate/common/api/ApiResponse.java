package com.group13.postgraduate.common.api;

import java.util.Map;

public record ApiResponse<T>(String code, String message, T data, Map<String, String> errors) {

    public ApiResponse {
        errors = Map.copyOf(errors);
    }

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>("OK", "请求成功", data, Map.of());
    }

    public static ApiResponse<Void> error(String code, String message) {
        return error(code, message, Map.of());
    }

    public static ApiResponse<Void> error(String code, String message, Map<String, String> errors) {
        return new ApiResponse<>(code, message, null, errors);
    }
}
