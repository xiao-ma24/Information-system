package com.lab.reservation.dto;

import lombok.Data;

public class NotificationSubscriptionDTO {

    @Data
    public static class Item {
        private String eventType;
        private Boolean enabled;
    }
}
