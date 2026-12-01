package com.lab.reservation.vo.teaching;

import lombok.Data;

@Data
public class AvailableTeachingLab {
    private Long id;
    private String name;
    private Integer capacity;
    private String configuration;
}
