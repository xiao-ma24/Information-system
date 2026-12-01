package com.ustb.asset.module3_lease.dto;

import java.time.LocalDate;

public record AllocateRequest(String empId, String spaceId, LocalDate checkInDate, String remark) {
}
