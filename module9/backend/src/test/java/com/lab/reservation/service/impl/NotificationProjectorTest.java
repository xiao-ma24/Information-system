package com.lab.reservation.service.impl;

import com.lab.reservation.entity.Equipment;
import com.lab.reservation.entity.Notification;
import com.lab.reservation.entity.NotificationSubscription;
import com.lab.reservation.entity.OrderEvent;
import com.lab.reservation.entity.Reservation;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.NotificationMapper;
import com.lab.reservation.mapper.NotificationSubscriptionMapper;
import com.lab.reservation.mapper.ReservationMapper;
import com.lab.reservation.service.NotificationSseService;
import com.lab.reservation.service.NotificationWsService;
import com.lab.reservation.vo.NotificationVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationProjector unit tests")
class NotificationProjectorTest {

    @Mock
    private NotificationMapper notificationMapper;

    @Mock
    private NotificationSubscriptionMapper notificationSubscriptionMapper;

    @Mock
    private ReservationMapper reservationMapper;

    @Mock
    private EquipmentMapper equipmentMapper;

    @Mock
    private NotificationSseService notificationSseService;

    @Mock
    private NotificationWsService notificationWsService;

    @Mock
    private com.lab.reservation.mapper.LabMapper labMapper;

    @InjectMocks
    private NotificationProjector notificationProjector;

    @Test
    @DisplayName("only owner receives notification")
    void project_onlyOwnerReceivesNotification() {
        OrderEvent event = baseEvent("approve");
        event.setOperator("admin01");

        NotificationSubscription ownerSub = new NotificationSubscription();
        ownerSub.setUserId(10L);
        ownerSub.setEventType("approve");
        ownerSub.setEnabled(true);
        NotificationSubscription adminSub = new NotificationSubscription();
        adminSub.setUserId(99L);
        adminSub.setEventType("approve");
        adminSub.setEnabled(true);
        when(notificationSubscriptionMapper.selectList(any()))
                .thenReturn(java.util.Arrays.asList(ownerSub, adminSub));

        mockReservationAndEquipment();

        notificationProjector.project(event);

        ArgumentCaptor<Notification> notificationCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationMapper, times(1)).insert(notificationCaptor.capture());
        assertEquals(10L, notificationCaptor.getValue().getUserId());
        verify(notificationWsService, times(1)).push(any(Long.class), any(NotificationVO.class));
        verify(notificationWsService, never()).push(org.mockito.ArgumentMatchers.eq(99L), any(NotificationVO.class));
    }

    @ParameterizedTest
    @CsvSource({
            "auto-check-in,check-in,设备已签到",
            "auto-check-out,check-out,设备已归还"
    })
    @DisplayName("auto-check-in/out normalization")
    void project_normalizesAutoCheckActions(String action, String expectedNormalizedAction, String expectedOwnerTitle) {
        OrderEvent event = baseEvent(action);
        when(notificationSubscriptionMapper.selectList(any())).thenReturn(Collections.emptyList());
        mockReservationAndEquipment();

        notificationProjector.project(event);

        ArgumentCaptor<Notification> notificationCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationMapper).insert(notificationCaptor.capture());
        Notification notification = notificationCaptor.getValue();
        assertEquals("usage", notification.getType());
        assertEquals(expectedOwnerTitle, notification.getTitle());
        assertTrue(notification.getContent().contains("示波器"));
        assertFalse(notification.getContent().contains(expectedNormalizedAction.equals("check-in") ? "auto-check-in" : "auto-check-out"));
    }

    @Test
    @DisplayName("ws push called with normalized payload")
    void project_pushesNormalizedPayloadToWs() {
        OrderEvent event = baseEvent("auto-check-in");
        when(notificationSubscriptionMapper.selectList(any())).thenReturn(Collections.emptyList());
        mockReservationAndEquipment();
        doAnswer(invocation -> {
            Notification saved = invocation.getArgument(0);
            saved.setId(555L);
            return 1;
        }).when(notificationMapper).insert(any(Notification.class));

        notificationProjector.project(event);

        ArgumentCaptor<Long> userIdCaptor = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<NotificationVO> payloadCaptor = ArgumentCaptor.forClass(NotificationVO.class);
        verify(notificationWsService).push(userIdCaptor.capture(), payloadCaptor.capture());

        NotificationVO payload = payloadCaptor.getValue();
        assertEquals(10L, userIdCaptor.getValue());
        assertEquals(555L, payload.getId());
        assertEquals(100L, payload.getReservationId());
        assertEquals("usage", payload.getType());
        assertEquals("设备已签到", payload.getTitle());
        assertTrue(payload.getContent().contains("您已签到使用"));
        assertFalse(payload.isRead());
        assertEquals(event.getTimestamp(), payload.getCreatedAt());
    }

    @Test
    void teachingApprovalDeliversScheduleSnapshotToTeacher() {
        OrderEvent event = baseEvent("reschedule-approve");
        event.setOperator("admin");
        event.setComment("数据库实验第3周：原安排 A 室，现调整为周二 14:00–16:00 B 室");
        Reservation session = new Reservation();
        session.setSourceType("teaching");
        when(reservationMapper.selectById(100L)).thenReturn(session);
        notificationProjector.doProject(event);
        ArgumentCaptor<Notification> notice = ArgumentCaptor.forClass(Notification.class);
        verify(notificationMapper).insert(notice.capture());
        assertEquals(10L, notice.getValue().getUserId());
        assertEquals(event.getComment(), notice.getValue().getContent());
        assertEquals("实验课调课已通过", notice.getValue().getTitle());
    }

    private OrderEvent baseEvent(String action) {
        OrderEvent event = new OrderEvent();
        event.setId(1L);
        event.setReservationId(100L);
        event.setUserId(10L);
        event.setAction(action);
        event.setTimestamp(LocalDateTime.of(2026, 3, 1, 10, 0, 0));
        return event;
    }

    private void mockReservationAndEquipment() {
        Reservation reservation = new Reservation();
        reservation.setId(100L);
        reservation.setEquipmentId(200L);
        when(reservationMapper.selectById(100L)).thenReturn(reservation);

        Equipment equipment = new Equipment();
        equipment.setId(200L);
        equipment.setName("示波器");
        when(equipmentMapper.selectById(200L)).thenReturn(equipment);
    }
}
