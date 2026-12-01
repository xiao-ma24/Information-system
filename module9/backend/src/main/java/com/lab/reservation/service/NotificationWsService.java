package com.lab.reservation.service;

import com.lab.reservation.vo.NotificationVO;
import org.springframework.web.socket.WebSocketSession;

public interface NotificationWsService {
    void register(Long userId, WebSocketSession session);
    void unregister(Long userId, WebSocketSession session);
    void push(Long userId, NotificationVO payload);
}
