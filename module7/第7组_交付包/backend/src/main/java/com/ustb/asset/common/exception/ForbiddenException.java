package com.ustb.asset.common.exception;

/**
 * 权限不足异常
 * <p>
 * 与普通业务异常区分开：权限问题返回 code 403，前端可据此做特殊处理
 * （例如提示「请联系管理员开通权限」），而不是当成普通业务错误。
 */
public class ForbiddenException extends BusinessException {

    public ForbiddenException(String message) {
        super(403, message);
    }
}