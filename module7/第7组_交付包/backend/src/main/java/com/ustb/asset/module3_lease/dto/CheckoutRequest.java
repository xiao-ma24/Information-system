package com.ustb.asset.module3_lease.dto;

import java.time.LocalDate;

public record CheckoutRequest(LocalDate checkOutDate, String inspectionNote) {
}
