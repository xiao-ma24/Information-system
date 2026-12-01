package cn.faculty;

import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

final class Problem extends RuntimeException {
    final HttpStatus status;

    private Problem(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    static Problem invalid(String message) {
        return new Problem(HttpStatus.BAD_REQUEST, message);
    }

    static Problem forbidden() {
        return new Problem(HttpStatus.FORBIDDEN, "你没有权限办理或查看这条记录。");
    }

    static Problem missing() {
        return new Problem(HttpStatus.NOT_FOUND, "未找到这条记录。");
    }

    static Problem conflict(String message) {
        return new Problem(HttpStatus.CONFLICT, message);
    }
}

@RestControllerAdvice
class ProblemResponses {
    @ExceptionHandler(Problem.class)
    ResponseEntity<Map<String, Object>> business(Problem error) {
        return response(error.status, error.getMessage());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentNotValidException.class})
    ResponseEntity<Map<String, Object>> input(Exception error) {
        return response(HttpStatus.BAD_REQUEST, "请检查填写的字段、格式和取值。");
    }

    @ExceptionHandler({DataIntegrityViolationException.class, PessimisticLockingFailureException.class})
    ResponseEntity<Map<String, Object>> concurrentWrite() {
        return response(HttpStatus.CONFLICT, "记录重复或已被其他操作更新，请刷新后核对。");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String, Object>> upload() {
        return response(HttpStatus.PAYLOAD_TOO_LARGE, "单个附件最多 5 MB。");
    }

    private ResponseEntity<Map<String, Object>> response(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("status", status.value(), "message", message));
    }
}

