package com.lab.reservation.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab.reservation.service.NotificationWsService;
import com.lab.reservation.vo.NotificationVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationWsServiceImpl implements NotificationWsService {

    private final ObjectMapper objectMapper;
    private final Map<Long, Set<WebSocketSession>> sessionsByUser = new ConcurrentHashMap<>();

    @Override
    public void register(Long userId, WebSocketSession session) {
        if (userId == null || session == null) return;
        sessionsByUser.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(session);
    }

    @Override
    public void unregister(Long userId, WebSocketSession session) {
        if (userId == null || session == null) return;
        Set<WebSocketSession> sessions = sessionsByUser.get(userId);
        if (sessions != null) {
            sessions.remove(session);
            if (sessions.isEmpty()) {
                sessionsByUser.remove(userId, sessions);
            }
        }
    }

    @Override
    public void push(Long userId, NotificationVO payload) {
        if (userId == null || payload == null) return;

        Set<WebSocketSession> sessions = sessionsByUser.get(userId);
        if (sessions == null || sessions.isEmpty()) return;

        String json;
        try {
            Map<String, Object> message = new HashMap<>();
            message.put("type", "notification");
            message.put("data", payload);
            json = objectMapper.writeValueAsString(message);
        } catch (Exception e) {
            log.warn("Failed to serialize notification for userId={}: {}", userId, e.getMessage());
            return;
        }

        TextMessage textMessage = new TextMessage(json);
        for (WebSocketSession session : sessions) {
            try {
                synchronized (session) {
                    session.sendMessage(textMessage);
                }
            } catch (Exception e) {
                log.warn("Failed to push WS to userId={}: {}", userId, e.getMessage());
                unregister(userId, session);
                try {
                    if (session.isOpen()) {
                        session.close();
                    }
                } catch (Exception ignored) {
                }
            }
        }
    }
}
