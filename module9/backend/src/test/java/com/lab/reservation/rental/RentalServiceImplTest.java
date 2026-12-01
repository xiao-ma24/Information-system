package com.lab.reservation.rental;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.RescheduleDTO;
import com.lab.reservation.dto.ReservationDTO;
import com.lab.reservation.dto.UsageDTO;
import com.lab.reservation.dto.rental.RentalDTO;
import com.lab.reservation.entity.Equipment;
import com.lab.reservation.entity.Lab;
import com.lab.reservation.entity.Reservation;
import com.lab.reservation.entity.User;
import com.lab.reservation.entity.rental.ExternalRental;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.LabMapper;
import com.lab.reservation.mapper.ReservationMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.mapper.rental.ExternalRentalMapper;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.RescheduleService;
import com.lab.reservation.service.ReservationService;
import com.lab.reservation.service.UsageService;
import com.lab.reservation.service.rental.RentalServiceImpl;
import com.lab.reservation.vo.ReservationVO;
import com.lab.reservation.vo.rental.RentalVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RentalServiceImpl unit tests")
class RentalServiceImplTest {

    @Mock private ExternalRentalMapper rentals;
    @Mock private ReservationMapper reservations;
    @Mock private UserMapper users;
    @Mock private LabMapper labs;
    @Mock private EquipmentMapper equipment;
    @Mock private ReservationService reservationService;
    @Mock private UsageService usageService;
    @Mock private RescheduleService rescheduleService;

    @InjectMocks private RentalServiceImpl service;

    private User admin;
    private Reservation reservation;
    private ExternalRental rental;

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "rental-test"),
                ExternalRental.class);
    }

    @BeforeEach
    void setUp() {
        login(1L, "admin");
        admin = user(1L, "admin", "管理员");
        reservation = new Reservation();
        reservation.setId(55L);
        reservation.setUserId(1L);
        reservation.setLabId(2L);
        reservation.setSourceType("external");
        reservation.setDate(LocalDate.of(2030, 1, 1));
        reservation.setStartTime("09:00");
        reservation.setEndTime("11:00");
        reservation.setPurpose("校外合作实验");
        reservation.setParticipants(2);
        reservation.setStatus("approved");

        rental = new ExternalRental();
        rental.setId(100L);
        rental.setReservationId(55L);
        rental.setExternalOrg("Acme Lab");
        rental.setContactName("张三");
        rental.setContactPhone("13800000000");
        rental.setContractNo("HT-2030-001");
        rental.setAmount(new BigDecimal("1200.00"));
        rental.setPaymentStatus("unpaid");
        rental.setStatus("submitted");
        rental.setCreatedBy(1L);

        lenient().when(rentals.selectOne(any())).thenReturn(rental);
        lenient().when(rentals.selectById(anyLong())).thenReturn(rental);
        lenient().when(rentals.selectCount(any())).thenReturn(0L);
        lenient().when(rentals.update(isNull(), any())).thenReturn(1);
        lenient().when(rentals.insert(any())).thenAnswer(invocation -> {
            ExternalRental inserted = invocation.getArgument(0);
            inserted.setId(100L);
            return 1;
        });
        lenient().when(reservations.selectById(anyLong())).thenReturn(reservation);
        lenient().when(labs.selectById(anyLong())).thenReturn(lab());
        lenient().when(users.selectById(anyLong())).thenReturn(admin);
    }

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("create: admin creates external reservation and rental record")
    void createSuccess() {
        when(reservationService.createReservation(eq(1L), any())).thenReturn(createdReservation(55L));
        RentalDTO.Create request = createRequest();
        request.setExternalOrg("  Acme Lab  ");

        RentalVO vo = service.create(request);

        assertNotNull(vo);
        assertEquals("submitted", vo.getStatus());
        assertEquals("unpaid", vo.getPaymentStatus());
        assertEquals(55L, vo.getReservationId());
        assertEquals("Acme Lab", vo.getExternalOrg());
        ArgumentCaptor<ReservationDTO.CreateRequest> captor =
                ArgumentCaptor.forClass(ReservationDTO.CreateRequest.class);
        verify(reservationService).createReservation(eq(1L), captor.capture());
        assertEquals("external", captor.getValue().getSourceType());
        assertEquals(2L, captor.getValue().getLabId());
        verify(rentals).insert(any(ExternalRental.class));
    }

    @Test
    @DisplayName("create: student cannot create rental")
    void createForbiddenForStudent() {
        login(9L, "student");
        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(createRequest()));
        assertEquals(ErrorCode.FORBIDDEN.getCode(), ex.getCode());
        verifyNoInteractions(reservationService);
    }

    @Test
    @DisplayName("create: blank contract fields rejected with 7002")
    void createRejectsIncompleteContract() {
        RentalDTO.Create request = createRequest();
        request.setContractNo(" ");
        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(request));
        assertEquals(7002, ex.getCode());
    }

    @Test
    @DisplayName("create: negative amount rejected with 7002")
    void createRejectsNegativeAmount() {
        RentalDTO.Create request = createRequest();
        request.setAmount(new BigDecimal("-1.00"));
        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(request));
        assertEquals(7002, ex.getCode());
    }

    @Test
    @DisplayName("create: duplicate contract number rejected with 7005 before reservation")
    void createRejectsDuplicateContract() {
        when(rentals.selectCount(any())).thenReturn(1L);
        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(createRequest()));
        assertEquals(7005, ex.getCode());
        verifyNoInteractions(reservationService);
    }

    @Test
    @DisplayName("create: shared service failure prevents rental insert")
    void createDoesNotInsertWhenReservationFails() {
        when(reservationService.createReservation(anyLong(), any()))
                .thenThrow(new BusinessException(ErrorCode.TIME_SLOT_CONFLICT));
        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(createRequest()));
        assertEquals(ErrorCode.TIME_SLOT_CONFLICT.getCode(), ex.getCode());
        verify(rentals, never()).insert(any(ExternalRental.class));
    }

    @Test
    @DisplayName("create: duplicate key on insert maps to 7005")
    void createMapsDuplicateInsert() {
        when(reservationService.createReservation(anyLong(), any())).thenReturn(createdReservation(55L));
        org.mockito.Mockito.doThrow(new DuplicateKeyException("duplicate"))
                .when(rentals).insert(any());
        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(createRequest()));
        assertEquals(7005, ex.getCode());
    }

    @Test
    @DisplayName("payment: unpaid to paid succeeds")
    void paymentUnpaidToPaid() {
        RentalDTO.Payment request = new RentalDTO.Payment();
        request.setPaymentStatus("paid");
        request.setRemark("已转账");

        RentalVO vo = service.updatePayment(100L, request);

        assertEquals("paid", vo.getPaymentStatus());
        verify(rentals).update(isNull(), any());
    }

    @Test
    @DisplayName("payment: paid to refunded succeeds")
    void paymentPaidToRefunded() {
        rental.setPaymentStatus("paid");
        RentalDTO.Payment request = new RentalDTO.Payment();
        request.setPaymentStatus("refunded");

        RentalVO vo = service.updatePayment(100L, request);

        assertEquals("refunded", vo.getPaymentStatus());
    }

    @Test
    @DisplayName("payment: paid to paid rejected with 7004")
    void paymentRejectsSameStatus() {
        rental.setPaymentStatus("paid");
        RentalDTO.Payment request = new RentalDTO.Payment();
        request.setPaymentStatus("paid");
        BusinessException ex = assertThrows(BusinessException.class, () -> service.updatePayment(100L, request));
        assertEquals(7004, ex.getCode());
        verify(rentals, never()).update(isNull(), any());
    }

    @Test
    @DisplayName("payment: refunded cannot return to paid")
    void paymentRejectsRefundedToPaid() {
        rental.setPaymentStatus("refunded");
        RentalDTO.Payment request = new RentalDTO.Payment();
        request.setPaymentStatus("paid");
        BusinessException ex = assertThrows(BusinessException.class, () -> service.updatePayment(100L, request));
        assertEquals(7004, ex.getCode());
    }

    @Test
    @DisplayName("handover: approved paid rental checks in and marks handed_over")
    void handoverSuccess() {
        rental.setPaymentStatus("paid");
        RentalDTO.Handover request = new RentalDTO.Handover();
        request.setHandoverNo("JJ-2030-001");

        RentalVO vo = service.handover(100L, request);

        assertEquals("handed_over", vo.getStatus());
        assertEquals("JJ-2030-001", vo.getHandoverNo());
        verify(usageService).submitAction(eq(1L), argThat((UsageDTO.ActionRequest action) ->
                "check-in".equals(action.getAction()) && Long.valueOf(55L).equals(action.getReservationId())));
    }

    @Test
    @DisplayName("handover: unpaid rental rejected with 7004")
    void handoverRejectsUnpaid() {
        RentalDTO.Handover request = new RentalDTO.Handover();
        request.setHandoverNo("JJ-2030-001");
        BusinessException ex = assertThrows(BusinessException.class, () -> service.handover(100L, request));
        assertEquals(7004, ex.getCode());
        verify(usageService, never()).submitAction(anyLong(), any());
    }

    @Test
    @DisplayName("handover: unapproved reservation rejected with 7003")
    void handoverRejectsUnapprovedReservation() {
        rental.setPaymentStatus("paid");
        reservation.setStatus("pending");
        RentalDTO.Handover request = new RentalDTO.Handover();
        request.setHandoverNo("JJ-2030-001");
        BusinessException ex = assertThrows(BusinessException.class, () -> service.handover(100L, request));
        assertEquals(7003, ex.getCode());
        verify(usageService, never()).submitAction(anyLong(), any());
    }

    @Test
    @DisplayName("handover: already handed over rejected with 7003")
    void handoverRejectsWrongStatus() {
        rental.setPaymentStatus("paid");
        rental.setStatus("handed_over");
        RentalDTO.Handover request = new RentalDTO.Handover();
        request.setHandoverNo("JJ-2030-002");
        BusinessException ex = assertThrows(BusinessException.class, () -> service.handover(100L, request));
        assertEquals(7003, ex.getCode());
    }

    @Test
    @DisplayName("handover: duplicate handover number rejected with 7005")
    void handoverRejectsDuplicateNumber() {
        rental.setPaymentStatus("paid");
        when(rentals.selectCount(any())).thenReturn(1L);
        RentalDTO.Handover request = new RentalDTO.Handover();
        request.setHandoverNo("JJ-2030-001");
        BusinessException ex = assertThrows(BusinessException.class, () -> service.handover(100L, request));
        assertEquals(7005, ex.getCode());
        verify(usageService, never()).submitAction(anyLong(), any());
    }

    @Test
    @DisplayName("handover: usage failure propagates and rental stays submitted")
    void handoverRollsBackWhenUsageFails() {
        rental.setPaymentStatus("paid");
        org.mockito.Mockito.doThrow(new BusinessException(ErrorCode.TIME_RANGE_INVALID))
                .when(usageService).submitAction(anyLong(), any());
        RentalDTO.Handover request = new RentalDTO.Handover();
        request.setHandoverNo("JJ-2030-001");
        BusinessException ex = assertThrows(BusinessException.class, () -> service.handover(100L, request));
        assertEquals(ErrorCode.TIME_RANGE_INVALID.getCode(), ex.getCode());
        verify(rentals, never()).update(isNull(), any());
    }

    @Test
    @DisplayName("handover: conditional update conflict rejected with 7003")
    void handoverRejectsConcurrentChange() {
        rental.setPaymentStatus("paid");
        when(rentals.update(isNull(), any())).thenReturn(0);
        RentalDTO.Handover request = new RentalDTO.Handover();
        request.setHandoverNo("JJ-2030-001");
        BusinessException ex = assertThrows(BusinessException.class, () -> service.handover(100L, request));
        assertEquals(7003, ex.getCode());
        verify(usageService).submitAction(anyLong(), any());
    }

    @Test
    @DisplayName("return: handed over rental checks out and marks returned")
    void returnSuccess() {
        rental.setStatus("handed_over");
        reservation.setStatus("in-use");
        RentalDTO.Return request = new RentalDTO.Return();
        request.setReturnNo("GH-2030-001");
        request.setIssueNo("WT-2030-001");

        RentalVO vo = service.returnRental(100L, request);

        assertEquals("returned", vo.getStatus());
        assertEquals("GH-2030-001", vo.getReturnNo());
        verify(usageService).submitAction(eq(1L), argThat((UsageDTO.ActionRequest action) ->
                "check-out".equals(action.getAction())));
    }

    @Test
    @DisplayName("return: duplicate return rejected with 7003 without another check-out")
    void returnRejectsDuplicate() {
        rental.setStatus("returned");
        RentalDTO.Return request = new RentalDTO.Return();
        request.setReturnNo("GH-2030-001");
        BusinessException ex = assertThrows(BusinessException.class, () -> service.returnRental(100L, request));
        assertEquals(7003, ex.getCode());
        verify(usageService, never()).submitAction(anyLong(), any());
    }

    @Test
    @DisplayName("return: duplicate return number rejected with 7005")
    void returnRejectsDuplicateNumber() {
        rental.setStatus("handed_over");
        when(rentals.selectCount(any())).thenReturn(1L);
        RentalDTO.Return request = new RentalDTO.Return();
        request.setReturnNo("GH-2030-001");
        BusinessException ex = assertThrows(BusinessException.class, () -> service.returnRental(100L, request));
        assertEquals(7005, ex.getCode());
        verify(usageService, never()).submitAction(anyLong(), any());
    }

    @Test
    @DisplayName("cancel: submitted rental cancels shared reservation")
    void cancelSuccess() {
        service.cancel(100L);
        verify(reservationService).cancelReservation(55L, 1L);
        verify(rentals).update(isNull(), any());
    }

    @Test
    @DisplayName("cancel: handed over rental rejected with 7003")
    void cancelRejectsHandedOver() {
        rental.setStatus("handed_over");
        BusinessException ex = assertThrows(BusinessException.class, () -> service.cancel(100L));
        assertEquals(7003, ex.getCode());
        verify(reservationService, never()).cancelReservation(anyLong(), anyLong());
    }

    @Test
    @DisplayName("cancel: shared cancel failure leaves rental untouched")
    void cancelDoesNotChangeRentalWhenSharedFails() {
        org.mockito.Mockito.doThrow(new BusinessException(ErrorCode.CANCEL_TIMEOUT))
                .when(reservationService).cancelReservation(anyLong(), anyLong());
        BusinessException ex = assertThrows(BusinessException.class, () -> service.cancel(100L));
        assertEquals(ErrorCode.CANCEL_TIMEOUT.getCode(), ex.getCode());
        verify(rentals, never()).update(isNull(), any());
    }

    @Test
    @DisplayName("reschedule: submitted approved rental delegates to shared service")
    void rescheduleSuccess() {
        RescheduleDTO.Create request = rescheduleRequest();
        service.reschedule(100L, request);
        verify(rescheduleService).submit(eq(55L), eq(request));
    }

    @Test
    @DisplayName("reschedule: handed over rental rejected with 7003")
    void rescheduleRejectsHandedOver() {
        rental.setStatus("handed_over");
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.reschedule(100L, rescheduleRequest()));
        assertEquals(7003, ex.getCode());
        verifyNoInteractions(rescheduleService);
    }

    @Test
    @DisplayName("reschedule: unapproved original reservation rejected with 7003")
    void rescheduleRejectsUnapproved() {
        reservation.setStatus("pending");
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.reschedule(100L, rescheduleRequest()));
        assertEquals(7003, ex.getCode());
        verifyNoInteractions(rescheduleService);
    }

    @Test
    @DisplayName("detail: missing rental returns 7001")
    void detailNotFound() {
        when(rentals.selectById(anyLong())).thenReturn(null);
        BusinessException ex = assertThrows(BusinessException.class, () -> service.detail(404L));
        assertEquals(7001, ex.getCode());
    }

    @Test
    @DisplayName("detail and list: non-admin rejected with 403")
    void queryForbiddenForNonAdmin() {
        login(9L, "teacher");
        assertEquals(ErrorCode.FORBIDDEN.getCode(),
                assertThrows(BusinessException.class, () -> service.detail(100L)).getCode());
        RentalDTO.Query query = new RentalDTO.Query();
        assertEquals(ErrorCode.FORBIDDEN.getCode(),
                assertThrows(BusinessException.class, () -> service.list(query)).getCode());
    }

    @Test
    @DisplayName("list: admin gets paginated records with reservation facts")
    void listReturnsPage() {
        Page<ExternalRental> page = new Page<>(1, 10);
        page.setRecords(java.util.List.of(rental));
        page.setTotal(1);
        when(rentals.selectPage(any(), any())).thenReturn(page);
        when(reservations.selectBatchIds(any())).thenReturn(java.util.List.of(reservation));

        PageResult<RentalVO> result = service.list(new RentalDTO.Query());

        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertEquals("approved", result.getRecords().get(0).getReservationStatus());
        assertEquals("2030-01-01", result.getRecords().get(0).getDate());
    }

    private RentalDTO.Create createRequest() {
        RentalDTO.Create request = new RentalDTO.Create();
        request.setExternalOrg("Acme Lab");
        request.setContactName("张三");
        request.setContactPhone("13800000000");
        request.setContractNo("HT-2030-001");
        request.setAmount(new BigDecimal("1200.00"));
        request.setLabId(2L);
        request.setDate("2030-01-01");
        request.setStartTime("09:00");
        request.setEndTime("11:00");
        request.setPurpose("校外合作实验");
        request.setParticipants(2);
        return request;
    }

    private RescheduleDTO.Create rescheduleRequest() {
        RescheduleDTO.Create request = new RescheduleDTO.Create();
        request.setLabId(2L);
        request.setDate("2030-01-02");
        request.setStartTime("09:00");
        request.setEndTime("11:00");
        request.setReason("对方时间调整");
        return request;
    }

    private ReservationVO createdReservation(Long id) {
        ReservationVO vo = new ReservationVO();
        vo.setId(id);
        vo.setLabId(2L);
        vo.setSourceType("external");
        vo.setStatus("pending");
        vo.setDate("2030-01-01");
        vo.setStartTime("09:00");
        vo.setEndTime("11:00");
        return vo;
    }

    private User user(Long id, String role, String realName) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        user.setRealName(realName);
        user.setStatus("active");
        return user;
    }

    private Lab lab() {
        Lab lab = new Lab();
        lab.setId(2L);
        lab.setName("共享实验中心");
        lab.setLabType("shared");
        return lab;
    }

    private void login(Long id, String role) {
        User current = user(id, role, id + "-" + role);
        LoginUser loginUser = new LoginUser(current);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities()));
    }
}
