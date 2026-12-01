package com.ustb.asset.common.exception;

import com.ustb.asset.common.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 权限异常专用处理器
 * <p>
 * 必须单独成一个 Advice 并在类级别指定最高优先级。
 * 若与 BusinessException 的处理器放在同一个类里，
 * Spring 会按类内声明顺序或继承关系匹配，导致 ForbiddenException
 * 被父类的 BusinessException 处理器抢走，code 变成 500。
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class ForbiddenExceptionHandler {

    @ExceptionHandler(ForbiddenException.class)
    public Result<Void> handleForbidden(ForbiddenException e) {
        log.warn("权限不足: {}", e.getMessage());
        return Result.fail(403, e.getMessage());
    }
}