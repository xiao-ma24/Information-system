package com.group13.postgraduate.common.auth;

import java.util.Objects;

public record ManagementScope(BusinessModule module, String unitId, String batchId) {
    public ManagementScope {
        Objects.requireNonNull(module);
        if (unitId == null || unitId.isBlank() || batchId == null || batchId.isBlank()) {
            throw new IllegalArgumentException("管理范围必须指定单位及批次");
        }
    }
}
