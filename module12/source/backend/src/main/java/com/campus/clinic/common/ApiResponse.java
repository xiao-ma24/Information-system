package com.campus.clinic.common;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class ApiResponse {

    public static Map<String, Object> ok(Object data) {
        return body("OK", "", data);
    }

    public static Map<String, Object> body(String code, String message, Object data) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("code", code);
        map.put("message", message);
        map.put("data", data);
        map.put("requestId", UUID.randomUUID().toString());
        return map;
    }
}
