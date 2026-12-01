package com.lab.reservation.service.impl;

import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.entity.*;
import com.lab.reservation.mapper.*;
import com.lab.reservation.vo.OrderVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrderServiceImpl unit tests")
class OrderServiceImplTest {

    @Mock
    private ReservationMapper reservationMapper;

    @Mock
    private OrderEventMapper orderEventMapper;

    @Mock
    private UserMapper userMapper;

    @Mock
    private EquipmentMapper equipmentMapper;

    @Mock
    private NotificationProjector notificationProjector;

    @Mock
    private com.lab.reservation.mapper.LabMapper labMapper;

    @Mock private com.lab.reservation.mapper.RescheduleRequestMapper reschedules;

    @InjectMocks
    private OrderServiceImpl orderService;

    private Reservation testReservation;
    private User testUser;
    private Equipment testEquipment;
    private OrderEvent submitEvent;
    private OrderEvent approveEvent;

    @BeforeEach
    void setUp() {
        com.lab.reservation.TestTables.init();
        testReservation = new Reservation();
        testReservation.setId(1L);
        testReservation.setUserId(1L);
        testReservation.setEquipmentId(1L);
        testReservation.setDate(LocalDate.of(2026, 3, 1));
        testReservation.setStartTime("09:00");
        testReservation.setEndTime("10:00");
        testReservation.setStatus("approved");

        testUser = new User();
        testUser.setId(1L);
        testUser.setRealName("Test User");
        testUser.setRole("student");
        com.lab.reservation.security.LoginUser login = new com.lab.reservation.security.LoginUser(testUser);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
            new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(login, null, login.getAuthorities()));

        testEquipment = new Equipment();
        testEquipment.setId(1L);
        testEquipment.setName("Oscilloscope");

        submitEvent = new OrderEvent();
        submitEvent.setId(1L);
        submitEvent.setReservationId(1L);
        submitEvent.setAction("submit");
        submitEvent.setOperator("Test User");
        submitEvent.setComment("Submit reservation");
        submitEvent.setTimestamp(LocalDateTime.of(2026, 2, 28, 10, 0));

        approveEvent = new OrderEvent();
        approveEvent.setId(2L);
        approveEvent.setReservationId(1L);
        approveEvent.setAction("approve");
        approveEvent.setOperator("Admin");
        approveEvent.setComment("Approved");
        approveEvent.setTimestamp(LocalDateTime.of(2026, 2, 28, 11, 0));
    }

    @org.junit.jupiter.api.AfterEach
    void clearContext() { org.springframework.security.core.context.SecurityContextHolder.clearContext(); }

    @Test
    void anotherUsersOrderIsForbidden() {
        testReservation.setUserId(999L);
        when(reservationMapper.selectById(1L)).thenReturn(testReservation);
        assertEquals(ErrorCode.FORBIDDEN.getCode(), assertThrows(BusinessException.class,
            () -> orderService.getOrder(1L)).getCode());
        assertEquals(ErrorCode.FORBIDDEN.getCode(), assertThrows(BusinessException.class,
            () -> orderService.getOrderByReservation(1L)).getCode());
        verifyNoInteractions(orderEventMapper);
    }

    // ---- getOrder ----

    @Test
    @DisplayName("getOrder - success with timeline events")
    void getOrder_success() {
        when(reservationMapper.selectById(1L)).thenReturn(testReservation);
        when(userMapper.selectById(1L)).thenReturn(testUser);
        when(equipmentMapper.selectById(1L)).thenReturn(testEquipment);
        when(orderEventMapper.selectList(any())).thenReturn(Arrays.asList(submitEvent, approveEvent));

        OrderVO result = orderService.getOrder(1L);

        assertNotNull(result);
        assertEquals(1L, result.getReservationId());
        assertEquals("Test User", result.getUserName());
        assertEquals("Oscilloscope", result.getEquipmentName());
        assertEquals("approved", result.getStatus());
        assertNotNull(result.getTimeline());
        assertEquals(2, result.getTimeline().size());
        assertEquals("submit", result.getTimeline().get(0).getAction());
        assertEquals("approve", result.getTimeline().get(1).getAction());
    }

    @Test
    @DisplayName("getOrder - not found throws NOT_FOUND")
    void getOrder_notFound() {
        when(reservationMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> orderService.getOrder(999L));
        assertEquals(ErrorCode.NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("getOrder - with no events returns empty timeline")
    void getOrder_noEvents() {
        when(reservationMapper.selectById(1L)).thenReturn(testReservation);
        when(userMapper.selectById(1L)).thenReturn(testUser);
        when(equipmentMapper.selectById(1L)).thenReturn(testEquipment);
        when(orderEventMapper.selectList(any())).thenReturn(Collections.emptyList());

        OrderVO result = orderService.getOrder(1L);

        assertNotNull(result);
        assertTrue(result.getTimeline().isEmpty());
    }

    // ---- getOrderByReservation ----

    @Test
    @DisplayName("getOrderByReservation - delegates to same method as getOrder")
    void getOrderByReservation_success() {
        when(reservationMapper.selectById(1L)).thenReturn(testReservation);
        when(userMapper.selectById(1L)).thenReturn(testUser);
        when(equipmentMapper.selectById(1L)).thenReturn(testEquipment);
        when(orderEventMapper.selectList(any())).thenReturn(Collections.singletonList(submitEvent));

        OrderVO result = orderService.getOrderByReservation(1L);

        assertNotNull(result);
        assertEquals(1L, result.getReservationId());
    }

    // ---- addEvent ----

    @Test
    @DisplayName("addEvent - success")
    void addEvent_success() {
        Reservation reservation = new Reservation();
        reservation.setId(1L);
        reservation.setUserId(2L);
        when(reservationMapper.selectById(1L)).thenReturn(reservation);
        when(orderEventMapper.insert(any(OrderEvent.class))).thenReturn(1);

        assertDoesNotThrow(() -> orderService.addEvent(1L, "submit", "User A", "Submitted"));

        verify(orderEventMapper).insert(argThat(event ->
                event.getReservationId().equals(1L) &&
                event.getUserId().equals(2L) &&
                "submit".equals(event.getAction()) &&
                "User A".equals(event.getOperator()) &&
                "Submitted".equals(event.getComment()) &&
                event.getTimestamp() != null
        ));
        verify(notificationProjector).project(any(OrderEvent.class));
    }
}
