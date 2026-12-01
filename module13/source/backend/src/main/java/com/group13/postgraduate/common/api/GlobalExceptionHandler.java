package com.group13.postgraduate.common.api;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.dao.DataAccessException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<Object> handleAuthentication(AuthenticationException error) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error("INVALID_CREDENTIALS", "账号或密码不正确"));
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<Object> handleAccountDatabase(DataAccessException error) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiResponse.error("ACCOUNT_STORE_UNAVAILABLE", "账号服务暂时不可用，请联系组内负责人"));
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Object> handleBusinessError(ApiException error) {
        return ResponseEntity.status(error.status())
                .body(ApiResponse.error(error.code(), error.getMessage()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<Object> handleAccessDenied(AccessDeniedException error) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.error("FORBIDDEN", "无权办理此操作或访问该记录"));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException error, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        Map<String, String> fields = new LinkedHashMap<>();
        error.getBindingResult().getFieldErrors().forEach(field ->
                fields.putIfAbsent(field.getField(), field.getDefaultMessage()));
        return handleExceptionInternal(error,
                ApiResponse.error("VALIDATION_ERROR", "请检查输入内容", fields),
                headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception error, Object body,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (!(body instanceof ApiResponse<?>)) {
            String code = switch (status.value()) {
                case 400 -> "BAD_REQUEST";
                case 404 -> "NOT_FOUND";
                case 405 -> "METHOD_NOT_ALLOWED";
                case 415 -> "UNSUPPORTED_MEDIA_TYPE";
                case 413 -> "MATERIAL_TOO_LARGE";
                default -> "REQUEST_ERROR";
            };
            String message = switch (status.value()) {
                case 400 -> "请求参数或内容格式不正确";
                case 404 -> "记录或接口不存在";
                case 405 -> "该接口不支持此请求方法";
                case 415 -> "请求内容类型不受支持";
                case 413 -> "材料过大，每份文件最多5MB";
                default -> "请求无法处理";
            };
            body = ApiResponse.error(code, message);
        }
        return super.handleExceptionInternal(error, body, headers, status, request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> handleUnexpectedError(Exception error) {
        LOG.error("未处理的服务异常", error);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("INTERNAL_ERROR", "服务暂时无法处理，请稍后重试"));
    }
}
