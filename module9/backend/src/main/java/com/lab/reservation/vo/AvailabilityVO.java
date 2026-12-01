package com.lab.reservation.vo;
import lombok.Value;
@Value public class AvailabilityVO {
    boolean available;
    String reasonCode;
    String reason;
}
