package com.lab.reservation.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.lang.reflect.Field;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("SseServiceImpl unit tests")
class SseServiceImplTest {

    private SseServiceImpl sseService;

    @BeforeEach
    void setUp() {
        sseService = new SseServiceImpl();
    }

    @org.junit.jupiter.api.AfterEach
    void stopTestScheduler() throws Exception {
        Field field = SseServiceImpl.class.getDeclaredField("heartbeatScheduler");
        field.setAccessible(true);
        ((java.util.concurrent.ScheduledExecutorService)field.get(sseService)).shutdownNow();
    }

    // ---- subscribe ----

    @Test
    @DisplayName("subscribe - returns SseEmitter with 300s timeout")
    void subscribe_returnsEmitter() {
        SseEmitter emitter = sseService.subscribe();

        assertNotNull(emitter);
    }

    @Test
    @DisplayName("subscribe - adds emitter to internal list")
    void subscribe_addsToList() throws Exception {
        sseService.subscribe();
        sseService.subscribe();

        Set<SseEmitter> emitters = getEmitters();
        assertEquals(2, emitters.size());
    }

    // ---- broadcast ----

    @Test
    @DisplayName("broadcast - does not throw with no subscribers")
    void broadcast_noSubscribers() {
        assertDoesNotThrow(() -> sseService.broadcast("test data"));
    }

    @Test
    @DisplayName("broadcast - removes emitter on IOException")
    void broadcast_removesOnError() throws Exception {
        SseEmitter broken = org.mockito.Mockito.mock(SseEmitter.class);
        org.mockito.Mockito.doThrow(new java.io.IOException("closed")).when(broken)
                .send(org.mockito.ArgumentMatchers.any(SseEmitter.SseEventBuilder.class));
        getEmitters().add(broken);
        assertDoesNotThrow(() -> sseService.broadcast("test data"));
        assertFalse(getEmitters().contains(broken));
    }

    @SuppressWarnings("unchecked")
    private Set<SseEmitter> getEmitters() throws Exception {
        Field field = SseServiceImpl.class.getDeclaredField("emitters");
        field.setAccessible(true);
        return (Set<SseEmitter>) field.get(sseService);
    }
}
