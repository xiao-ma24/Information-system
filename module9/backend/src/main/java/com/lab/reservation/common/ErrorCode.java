package com.lab.reservation.common;

import lombok.Getter;

@Getter
public enum ErrorCode {

    // HTTP standard
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未授权，请重新登录"),
    FORBIDDEN(403, "拒绝访问"),
    NOT_FOUND(404, "请求的资源不存在"),
    INTERNAL_ERROR(500, "服务器内部错误"),

    // User module 1001-1006
    USER_LOGIN_FAILED(1001, "用户名或密码错误"),
    USER_DISABLED(1002, "账号已被禁用"),
    CAPTCHA_ERROR(1003, "验证码错误"),
    USERNAME_EXISTS(1004, "用户名已存在"),
    USER_PENDING_APPROVAL(1005, "账号待管理员审核"),
    USER_REVIEW_STATUS_INVALID(1006, "仅待审核用户可执行审核操作"),

    // Equipment module 2001-2003
    EQUIPMENT_NOT_FOUND(2001, "设备不存在"),
    EQUIPMENT_UNAVAILABLE(2002, "设备当前不可用"),
    EQUIPMENT_RESERVED(2003, "设备已被预约"),

    // Reservation module 3001-3005
    TIME_SLOT_CONFLICT(3001, "预约时段冲突"),
    MAX_RESERVATION_EXCEEDED(3002, "超过最大预约数量限制"),
    CREDIT_INSUFFICIENT(3003, "信用积分不足"),
    CANCEL_TIMEOUT(3004, "已超过取消时间限制"),
    RESERVATION_PROCESSED(3005, "预约不存在或已被处理"),

    // Lab module 4001-4002
    LAB_NOT_FOUND(4001, "实验室不存在"),
    LAB_CLOSED(4002, "实验室未开放"),
    DATE_TIME_INVALID(3006, "日期或时间格式错误"),
    TIME_RANGE_INVALID(3007, "开始时间必须早于结束时间"),
    RESERVATION_TIME_PAST(3008, "预约开始时间必须晚于当前时间"),
    OUTSIDE_OPEN_HOURS(3009, "预约时间必须在实验室开放时间内"),
    ADVANCE_DAYS_EXCEEDED(3010, "超过最大提前预约天数限制"),
    DURATION_EXCEEDED(3011, "预约时长超过限制"),
    LAB_TYPE_INVALID(4003, "场地用途不匹配"),
    LAB_CLOSURE_CONFLICT(4004, "场地封闭时段冲突"),
    GRADE_NOT_ALLOWED(3012, "仅大三和大四学生可预约"),
    BOOKING_PERMISSION_DENIED(3013, "尚未取得预约许可"),
    SOURCE_TYPE_INVALID(3014, "预约来源无效或无权限"),
    EQUIPMENT_LAB_MISMATCH(2004, "设备不属于指定实验室"),
    RESCHEDULE_PENDING(3015, "已有待审批的改期申请"),
    RESCHEDULE_PROCESSED(3016, "改期申请已处理或原预约已变化"),
    ADVISOR_REQUIRED(3017, "学生预约必须填写指导教师"),
    CAPACITY_EXCEEDED(3018, "使用人数超过实验室容量"),
    EQUIPMENT_STATE_INVALID(2005, "设备状态变更不允许"),
    RESOURCE_REFERENCED(4005, "资源已有业务或审计记录，不可删除");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
