package com.lab.reservation.service.teaching;

import com.lab.reservation.common.BusinessException;

/**
 * 组员2 教学排课模块私有错误码（6001-6099），不修改公共 ErrorCode。
 */
public final class TeachingErrors {

    public static final int COURSE_NOT_FOUND = 6001;
    public static final int COURSE_PERMISSION_DENIED = 6002;
    public static final int BATCH_INVALID = 6003;
    public static final int COURSE_HAS_ACTIVE_SESSIONS = 6004;
    public static final int COURSE_CODE_DUPLICATED = 6005;

    private TeachingErrors() {
    }

    public static BusinessException courseNotFound() {
        return new BusinessException(COURSE_NOT_FOUND, "课程不存在");
    }

    public static BusinessException permissionDenied() {
        return new BusinessException(COURSE_PERMISSION_DENIED, "课程权限不足");
    }

    public static BusinessException permissionDenied(String message) {
        return new BusinessException(COURSE_PERMISSION_DENIED, message);
    }

    public static BusinessException batchInvalid(String message) {
        return new BusinessException(BATCH_INVALID, message);
    }

    public static BusinessException courseHasActiveSessions() {
        return new BusinessException(COURSE_HAS_ACTIVE_SESSIONS, "课程仍有有效课次");
    }

    public static BusinessException courseCodeDuplicated() {
        return new BusinessException(COURSE_CODE_DUPLICATED, "课程代码已存在");
    }
}
