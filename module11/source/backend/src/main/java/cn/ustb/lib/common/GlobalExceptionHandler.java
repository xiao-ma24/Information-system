package cn.ustb.lib.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(ApiException.class)
	public ResponseEntity<ApiResponse<Void>> handleApi(ApiException e) {
		return ResponseEntity.status(e.status()).body(ApiResponse.err(e.status(), e.getMessage()));
	}

	@ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentNotValidException.class})
	public ResponseEntity<ApiResponse<Void>> handleInvalidBody(Exception e) {
		return ResponseEntity.badRequest().body(ApiResponse.err(400, "请求数据缺失或格式不正确"));
	}

	@ExceptionHandler(NoResourceFoundException.class)
	public ResponseEntity<ApiResponse<Void>> handleNotFound(NoResourceFoundException e) {
		return ResponseEntity.status(404).body(ApiResponse.err(404, "资源不存在"));
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiResponse<Void>> handleOther(Exception e) {
		log.error("unhandled", e);
		return ResponseEntity.status(500).body(ApiResponse.err(500, "服务内部错误"));
	}
}
