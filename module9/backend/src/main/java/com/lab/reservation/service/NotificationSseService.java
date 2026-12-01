package com.lab.reservation.service;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface NotificationSseService {
    SseEmitter subscribe(Long userId);
    void push(Long userId);
}
