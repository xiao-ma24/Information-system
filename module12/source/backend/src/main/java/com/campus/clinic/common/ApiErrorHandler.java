package com.campus.clinic.common;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class ApiErrorHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiErrorHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> api(ApiException error) {
        return ResponseEntity.status(error.getStatus())
            .body(ApiResponse.body(error.getCode(), error.getMessage(), error.getData()));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, Object>> notFound() {
        return ResponseEntity.status(404).body(ApiResponse.body("NOT_FOUND", "资源不存在", null));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> badMethod(HttpRequestMethodNotSupportedException error) {
        return ResponseEntity.status(error.getStatusCode()).headers(error.getHeaders())
            .body(ApiResponse.body("METHOD_NOT_ALLOWED", "请求方法不受支持", null));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> badRequest() {
        return ResponseEntity.badRequest().body(ApiResponse.body("BAD_REQUEST", "请求内容格式不正确", null));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> other(Exception error) {
        log.error("request failed", error);
        return ResponseEntity.status(500)
            .body(ApiResponse.body("SERVER_ERROR", "服务暂不可用，请稍后重试", null));
    }
}
