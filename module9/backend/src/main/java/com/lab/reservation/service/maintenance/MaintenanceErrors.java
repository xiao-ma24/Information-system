package com.lab.reservation.service.maintenance;

import com.lab.reservation.common.BusinessException;

/**
 * 组员4 日常运维模块私有错误码（8001-8099），不修改共享 ErrorCode。
 */
public final class MaintenanceErrors {

    public static final int FAULT_NOT_FOUND = 8001;
    public static final int FLOW_STATE_INVALID = 8002;
    public static final int STOCK_INSUFFICIENT = 8003;
    public static final int MATERIAL_REQUEST_NOT_FOUND = 8004;
    public static final int SCRAP_DUPLICATE = 8005;

    private MaintenanceErrors() {
    }

    public static BusinessException faultNotFound() {
        return new BusinessException(FAULT_NOT_FOUND, "报修记录不存在");
    }

    public static BusinessException flowInvalid() {
        return new BusinessException(FLOW_STATE_INVALID, "当前流程状态不允许该操作");
    }

    public static BusinessException stockInsufficient() {
        return new BusinessException(STOCK_INSUFFICIENT, "库存不足");
    }

    public static BusinessException materialRequestNotFound() {
        return new BusinessException(MATERIAL_REQUEST_NOT_FOUND, "物资申请不存在");
    }

    public static BusinessException scrapDuplicate() {
        return new BusinessException(SCRAP_DUPLICATE, "该设备已办理报废移交");
    }
}
