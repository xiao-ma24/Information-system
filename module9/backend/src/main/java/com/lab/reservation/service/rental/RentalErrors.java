package com.lab.reservation.service.rental;

/** 校外租借模块私有错误码，范围 7001-7099。 */
public final class RentalErrors {

    public static final int NOT_FOUND = 7001;
    public static final int CONTRACT_INVALID = 7002;
    public static final int STATUS_NOT_ALLOWED = 7003;
    public static final int PAYMENT_NOT_ALLOWED = 7004;
    public static final int NUMBER_DUPLICATED = 7005;

    public static final String MSG_NOT_FOUND = "租借记录不存在";
    public static final String MSG_CONTRACT_INVALID = "租借合同信息不完整或金额非法";
    public static final String MSG_STATUS_NOT_ALLOWED = "当前租借状态不允许该操作";
    public static final String MSG_PAYMENT_NOT_ALLOWED = "当前费用状态不允许该操作";
    public static final String MSG_NUMBER_DUPLICATED = "租借单号重复";

    private RentalErrors() {}
}
