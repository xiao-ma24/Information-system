package com.ustb.asset.common.exception;

import lombok.Getter;

/**
 * 业务异常
 * <p>
 * 用于主动抛出可读的业务错误，由全局异常处理器捕获并返回给前端。
 */
@Getter
public class BusinessException extends RuntimeException {

    private final Integer code;

    public BusinessException(String message) {
        super(message);
        this.code = 500;
    }

    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }
}