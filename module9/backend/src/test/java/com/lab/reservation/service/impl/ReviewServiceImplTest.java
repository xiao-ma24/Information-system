package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.ReviewDTO;
import com.lab.reservation.entity.*;
import com.lab.reservation.mapper.*;
import com.lab.reservation.service.OrderService;
import com.lab.reservation.vo.ReservationVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDate;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ReviewServiceImpl unit tests")
class ReviewServiceImplTest {

    @Mock
    private ReservationMapper reservationMapper;

    @Mock
    private UserMapper userMapper;

    @Mock
    private EquipmentMapper equipmentMapper;

    @Mock
    private LabMapper labMapper;

    @Mock
    private OrderService orderService;

    @Mock
    private com.lab.reservation.service.RuleService ruleService;

    @Mock
    private com.lab.reservation.service.VenueService venues;

    @InjectMocks
    private ReviewServiceImpl reviewService;

    private Reservation pendingReservation;
    private User reviewer;
    private User student;
    private Equipment equipment;
    private Lab lab;

    @BeforeEach
    void setUp() {
        com.lab.reservation.TestTables.init();
        pendingReservation = new Reservation();
        pendingReservation.setId(1L);
        pendingReservation.setUserId(2L);
        pendingReservation.setEquipmentId(1L);pendingReservation.setLabId(1L);pendingReservation.setSourceType("student");
        pendingReservation.setDate(com.lab.reservation.common.BusinessTime.today().plusDays(1));
        pendingReservation.setStartTime("09:00");
        pendingReservation.setEndTime("10:00");
        pendingReservation.setStatus("pending");

        reviewer = new User();
        reviewer.setId(10L);
        reviewer.setRealName("Admin Zhang");
        reviewer.setRole("admin");

        student = new User();
        student.setId(2L);
        student.setRealName("Student Li");

        equipment = new Equipment();
        equipment.setId(1L);
        equipment.setName("Microscope");
        equipment.setLabId(1L);
        equipment.setStatus("available");

        lab = new Lab();
        lab.setId(1L);
        lab.setName("Bio Lab");
        lab.setStatus("open");
        lenient().when(userMapper.selectOne(any())).thenReturn(student);
        lenient().when(reservationMapper.selectOne(any())).thenReturn(pendingReservation);
        lenient().when(equipmentMapper.selectById(1L)).thenReturn(equipment);
        lenient().when(labMapper.selectById(1L)).thenReturn(lab);
        lenient().when(userMapper.selectById(2L)).thenReturn(student);

        // Default equipment row lock stub for approve/modify branches.
        lenient().when(equipmentMapper.selectOne(any())).thenReturn(equipment);
    }

    // ---- getPendingReviews ----

    @Test
    @DisplayName("getPendingReviews - returns paginated pending reservations")
    void getPendingReviews_success() {
        Page<Reservation> page = new Page<>(1, 10);
        page.setRecords(Collections.singletonList(pendingReservation));
        page.setTotal(1);
        page.setPages(1);

        when(reservationMapper.selectPage(any(Page.class), any())).thenReturn(page);
        when(userMapper.selectBatchIds(any())).thenReturn(java.util.List.of(student, reviewer));
        when(equipmentMapper.selectBatchIds(any())).thenReturn(java.util.List.of(equipment));
        when(labMapper.selectBatchIds(any())).thenReturn(java.util.List.of(lab));

        PageResult<ReservationVO> result = reviewService.getPendingReviews(1, 10);

        assertNotNull(result);
        assertEquals(1, result.getRecords().size());
        assertEquals("pending", result.getRecords().get(0).getStatus());
    }

    // ---- getReviewedList ----

    @Test
    @DisplayName("getReviewedList - returns reviewed reservations")
    void getReviewedList_success() {
        Reservation approved = new Reservation();
        approved.setId(2L);
        approved.setUserId(2L);
        approved.setEquipmentId(1L);
        approved.setStatus("approved");
        approved.setReviewerId(10L);

        Page<Reservation> page = new Page<>(1, 10);
        page.setRecords(Collections.singletonList(approved));
        page.setTotal(1);
        page.setPages(1);

        when(reservationMapper.selectPage(any(Page.class), any())).thenReturn(page);
        when(userMapper.selectBatchIds(any())).thenReturn(java.util.List.of(student, reviewer));
        when(equipmentMapper.selectBatchIds(any())).thenReturn(java.util.List.of(equipment));
        when(labMapper.selectBatchIds(any())).thenReturn(java.util.List.of(lab));
        

        PageResult<ReservationVO> result = reviewService.getReviewedList(1, 10);

        assertNotNull(result);
        assertEquals(1, result.getRecords().size());
    }

    // ---- submitReview ----

    @Test
    @DisplayName("submitReview - approve success")
    void submitReview_approve() {
        ReviewDTO.ReviewRequest request = new ReviewDTO.ReviewRequest();
        request.setReservationId(1L);
        request.setAction("approve");
        request.setComment("Approved for experiment");

        when(reservationMapper.selectById(1L)).thenReturn(pendingReservation);
        when(userMapper.selectById(10L)).thenReturn(reviewer);
        when(reservationMapper.update(isNull(), any())).thenReturn(1);

        assertDoesNotThrow(() -> reviewService.submitReview(10L, request));

        verify(reservationMapper).update(isNull(), any());
        verify(orderService).addEvent(eq(1L), eq("approve"), eq("Admin Zhang"), eq("Approved for experiment"));
    }

    @Test
    @DisplayName("submitReview - reject success")
    void submitReview_reject() {
        ReviewDTO.ReviewRequest request = new ReviewDTO.ReviewRequest();
        request.setReservationId(1L);
        request.setAction("reject");
        request.setComment("No capacity");

        when(reservationMapper.selectById(1L)).thenReturn(pendingReservation);
        when(userMapper.selectById(10L)).thenReturn(reviewer);
        when(reservationMapper.update(isNull(), any())).thenReturn(1);

        assertDoesNotThrow(() -> reviewService.submitReview(10L, request));

        verify(reservationMapper).update(isNull(), any());
        verify(orderService).addEvent(eq(1L), eq("reject"), eq("Admin Zhang"), eq("No capacity"));
    }

    @Test
    @DisplayName("submitReview - modify with time adjustment")
    void submitReview_modify() {
        ReviewDTO.ReviewRequest request = new ReviewDTO.ReviewRequest();
        request.setReservationId(1L);
        request.setAction("modify");
        request.setModifiedStartTime("10:00");
        request.setModifiedEndTime("11:00");
        request.setComment("Adjusted time");

        when(reservationMapper.selectById(1L)).thenReturn(pendingReservation);
        when(userMapper.selectById(10L)).thenReturn(reviewer);
        when(reservationMapper.update(isNull(), any())).thenReturn(1);

        assertDoesNotThrow(() -> reviewService.submitReview(10L, request));

        verify(reservationMapper).update(isNull(), any());
    }

    @Test
    @DisplayName("submitReview - null reservation throws RESERVATION_PROCESSED")
    void submitReview_nullReservation() {
        ReviewDTO.ReviewRequest request = new ReviewDTO.ReviewRequest();
        request.setReservationId(999L);
        request.setAction("approve");

        when(reservationMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> reviewService.submitReview(10L, request));
        assertEquals(ErrorCode.RESERVATION_PROCESSED.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("submitReview - non-pending reservation throws RESERVATION_PROCESSED")
    void submitReview_nonPending() {
        pendingReservation.setStatus("approved");

        ReviewDTO.ReviewRequest request = new ReviewDTO.ReviewRequest();
        request.setReservationId(1L);
        request.setAction("approve");

        when(reservationMapper.selectById(1L)).thenReturn(pendingReservation);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> reviewService.submitReview(10L, request));
        assertEquals(ErrorCode.RESERVATION_PROCESSED.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("submitReview - invalid action throws BAD_REQUEST")
    void submitReview_invalidAction() {
        ReviewDTO.ReviewRequest request = new ReviewDTO.ReviewRequest();
        request.setReservationId(1L);
        request.setAction("invalid");

        when(reservationMapper.selectById(1L)).thenReturn(pendingReservation);
        when(userMapper.selectById(10L)).thenReturn(reviewer);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> reviewService.submitReview(10L, request));
        assertEquals(ErrorCode.BAD_REQUEST.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("submitReview - approve with null comment uses default message")
    void submitReview_approveNullComment() {
        ReviewDTO.ReviewRequest request = new ReviewDTO.ReviewRequest();
        request.setReservationId(1L);
        request.setAction("approve");
        request.setComment(null);

        when(reservationMapper.selectById(1L)).thenReturn(pendingReservation);
        when(userMapper.selectById(10L)).thenReturn(reviewer);
        when(reservationMapper.update(isNull(), any())).thenReturn(1);

        assertDoesNotThrow(() -> reviewService.submitReview(10L, request));
        verify(orderService).addEvent(eq(1L), eq("approve"), eq("Admin Zhang"), anyString());
    }

    @Test
    @DisplayName("submitReview - duplicate key from DB throws TIME_SLOT_CONFLICT")
    void submitReview_duplicateKeyConflict() {
        ReviewDTO.ReviewRequest request = new ReviewDTO.ReviewRequest();
        request.setReservationId(1L);
        request.setAction("approve");
        request.setComment("Approved for experiment");

        when(reservationMapper.selectById(1L)).thenReturn(pendingReservation);
        when(userMapper.selectById(10L)).thenReturn(reviewer);
        when(reservationMapper.update(isNull(), any()))
                .thenThrow(new DuplicateKeyException("duplicate"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> reviewService.submitReview(10L, request));
        assertEquals(ErrorCode.TIME_SLOT_CONFLICT.getCode(), ex.getCode());
        verify(orderService, never()).addEvent(anyLong(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("submitReview - approve lock equipment missing row throws EQUIPMENT_NOT_FOUND")
    void submitReview_approveLockEquipmentMissingRow() {
        ReviewDTO.ReviewRequest request = new ReviewDTO.ReviewRequest();
        request.setReservationId(1L);
        request.setAction("approve");

        when(reservationMapper.selectById(1L)).thenReturn(pendingReservation);
        when(userMapper.selectById(10L)).thenReturn(reviewer);
        doThrow(new BusinessException(ErrorCode.EQUIPMENT_NOT_FOUND)).when(venues).lockLabs(any());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> reviewService.submitReview(10L, request));
        assertEquals(ErrorCode.EQUIPMENT_NOT_FOUND.getCode(), ex.getCode());
        verify(reservationMapper, never()).update(any(Reservation.class), any());
    }

    @Test void reviewCannotApproveReversedInterval() {
        ReviewDTO.ReviewRequest request = new ReviewDTO.ReviewRequest();
        request.setReservationId(1L); request.setAction("modify");
        request.setModifiedStartTime("11:00"); request.setModifiedEndTime("10:00");
        when(reservationMapper.selectById(1L)).thenReturn(pendingReservation);
        when(userMapper.selectById(10L)).thenReturn(reviewer);
        assertEquals(ErrorCode.TIME_RANGE_INVALID.getCode(), assertThrows(BusinessException.class,
            () -> reviewService.submitReview(10L, request)).getCode());
        verify(reservationMapper, never()).update(any(), any());
    }
}
