package com.ustb.logistics.module.parking;

import com.ustb.logistics.common.BizException;
import com.ustb.logistics.module.auth.AccessService;
import com.ustb.logistics.module.auth.CurrentUser;
import com.ustb.logistics.module.charge.ChargePaidEvent;
import com.ustb.logistics.module.charge.ChargeRepository;
import com.ustb.logistics.module.charge.ChargeService;
import com.ustb.logistics.util.CodeGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ParkingServiceTest {
    ParkingRepository repo;
    ChargeRepository charges;
    ChargeService ledger;
    CodeGenerator codes;
    ParkingService service;
    final List<Object> events = new ArrayList<>();
    final ApplicationEventPublisher publisher = events::add;
    final ZoneId zone = ZoneId.of("Asia/Shanghai");
    final Long me = 6L;

    @BeforeEach void setup() {
        repo = mock(ParkingRepository.class); charges = mock(ChargeRepository.class);
        ledger = mock(ChargeService.class); codes = mock(CodeGenerator.class);
        service = new ParkingService(repo, charges, ledger, codes, true);
        when(repo.openEntry(anyString())).thenReturn(null);
        when(repo.permit(1L)).thenReturn(Map.of("permit_id", 1L, "owner_person_id", me, "plate_no", "京A12345"));
        when(codes.next("SF")).thenReturn("SF-DEMO");
        when(charges.findIdByNo("SF-DEMO")).thenReturn(10L);
        when(ledger.detail(10L)).thenReturn(Map.of("charge_id", 10L));
        when(charges.findStandard("校内停车计时", "校内车辆", LocalDate.now(zone).toString()))
                .thenReturn(Map.of("unit_price", new BigDecimal("5.00"), "free_minutes", 15));
    }

    @Test void onlyTeacherRoleAllowed() {
        var access = new AccessService(null);
        for (String role : AccessService.allRoles()) {
            var user = new CurrentUser("6", role, "T6", me, "老师", "学院", "教师");
            assertEquals(AccessService.TEACHER.equals(role), access.canUseTeacherParking(user));
        }
        assertFalse(access.canUseTeacherParking(null));
    }

    @Test void cannotUseAnotherTeachersVehicle() {
        assertEquals(403, assertThrows(BizException.class, () -> service.annual(7L, 1L)).getCode());
        verify(repo, never()).requestAnnual(anyString(), anyLong());
    }

    @Test void cannotBindAlreadyOwnedPlate() {
        when(repo.platePermits("京A12345")).thenReturn(List.of(Map.of("owner_person_id", 7L)));
        assertThrows(BizException.class, () -> service.bind(me, "京a12345"));
        verify(repo, never()).insertPermit(anyString(), anyLong());
    }

    @Test void rejectsInvalidPlate() { assertThrows(BizException.class, () -> service.bind(me, "bad")); }

    @Test void cannotBindAUnitVehicle() {
        when(repo.isUnitVehicle("京A12345")).thenReturn(true);
        assertEquals(409, assertThrows(BizException.class, () -> service.bind(me, "京a12345")).getCode());
        verify(repo, never()).insertPermit(anyString(), anyLong());
    }

    @Test void paidAnnualPreventsDuplicatePurchase() {
        when(repo.annualCoverage("京A12345", LocalDate.now())).thenReturn(List.of(Map.of("permit_id", 2L)));
        assertThrows(BizException.class, () -> service.annual(me, 1L));
    }

    @Test void unpaidAnnualRejectsAnotherApplication() {
        when(repo.platePermits("京A12345")).thenReturn(List.of(Map.of("permit_id", 2L)));
        when(repo.sourceBill("PARK_ANNUAL", 2L)).thenReturn(Map.of("charge_id", 10L, "charge_status", 0));
        assertEquals(409, assertThrows(BizException.class, () -> service.annual(me, 1L)).getCode());
        verify(repo, never()).requestAnnual(anyString(), anyLong());
    }

    @Test void annualApplicationWaitsForStaffToBill() {
        when(repo.pendingAnnual("京A12345")).thenReturn(null);
        assertEquals("PENDING", service.annual(me, 1L).get("status"));
        verify(repo).requestAnnual("京A12345", me);
        verifyNoInteractions(charges);
        verify(repo, never()).activate(anyLong(), any(), any());
    }

    @Test void coveredEntryDoesNotCreateSingleBill() {
        when(repo.annualCoverage("京A12345", LocalDate.now())).thenReturn(List.of(Map.of("permit_id", 2L)));
        when(repo.enter("京A12345", 2L, true)).thenReturn(20L);
        service.enter(me, 1L);
        verify(repo).enter("京A12345", 2L, true);
        verify(charges, never()).insertBill(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test void entryNeverCreatesBill() {
        when(repo.enter("京A12345", 1L, true)).thenReturn(20L);
        service.enter(me, 1L);
        verify(charges, never()).insertBill(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }


    @Test void duplicateEntryRejected() {
        when(repo.openEntry("京A12345")).thenReturn(Map.of("parking_id", 20L));
        assertThrows(BizException.class, () -> service.enter(me, 1L));
    }

    @Test void unpaidEntryCannotExit() {
        when(repo.record(20L)).thenReturn(Map.of("permit_id", 1L, "plate_no", "京A12345"));
        when(repo.sourceBill("PARK_ENTRY", 20L)).thenReturn(Map.of("charge_id", 10L, "charge_status", 0));
        assertEquals(409, assertThrows(BizException.class, () -> service.exit(me, 20L)).getCode());
        verify(repo, never()).exit(anyLong());
    }

    @Test void demoExitSettlesTheNewBillAndReleasesTheVehicle() {
        var parked = unpaidParkingRecord();
        when(repo.record(20L)).thenReturn(parked)
                .thenReturn(Map.of("permit_id", 1L, "exit_time", LocalDateTime.now(zone)));
        when(codes.next("PK")).thenReturn("PK-DEMO");

        var result = service.exit(me, 20L);

        assertEquals(new BigDecimal("5.00"), result.get("paidAmount"));
        verify(ledger).registerPayment(10L, me, new BigDecimal("5.00"), 5, "GATE-PK-DEMO", me);
        verify(repo).release(20L);
        verify(repo).exit(20L);
    }

    @Test void realExitKeepsTheNewBillPendingWithoutARecordedPayment() throws Exception {
        service = new ParkingService(repo, charges, ledger, codes, false);
        when(repo.record(20L)).thenReturn(unpaidParkingRecord());

        var pending = assertThrows(BizException.class, () -> service.exit(me, 20L));
        var tx = new AnnotationTransactionAttributeSource().getTransactionAttribute(
                ParkingService.class.getMethod("exit", Long.class, Long.class), ParkingService.class);

        assertEquals(409, pending.getCode());
        assertFalse(tx.rollbackOn(pending));
        assertTrue(tx.rollbackOn(new BizException("结算失败")));
        verify(charges).insertBill(eq("SF-DEMO"), eq(me), eq("校内停车计时"), eq(new BigDecimal("5.00")),
                anyString(), anyString(), eq("PARK_ENTRY"), eq(20L), anyString());
        verify(ledger, never()).registerPayment(any(), any(), any(), any(), any(), any());
        verify(repo, never()).exit(20L);
    }

    private Map<String, Object> unpaidParkingRecord() {
        return Map.of("permit_id", 1L, "plate_no", "京A12345", "entry_time", LocalDateTime.now(zone).minusMinutes(45));
    }

    @Test void otherPeoplesBillsCannotBePaid() {
        when(charges.findByIdForUpdate(10L)).thenReturn(Map.of("person_id", 7L, "source_type", "PARK_ENTRY"));
        assertEquals(403, assertThrows(BizException.class, () -> service.pay(me, 10L)).getCode());
    }

    @Test void duplicatePaymentIsIdempotent() {
        when(charges.findByIdForUpdate(10L)).thenReturn(Map.of("person_id", me, "source_type", "PARK_ENTRY", "charge_status", 2));
        service.pay(me, 10L);
        verify(ledger, never()).registerPayment(any(), any(), any(), any(), any(), any());
    }

    @Test void demoPaymentDisabledByDefaultConfiguration() {
        service = new ParkingService(repo, charges, ledger, codes, false);
        assertEquals(403, assertThrows(BizException.class, () -> service.pay(me, 10L)).getCode());
    }

    @Test void fullAnnualPaymentPublishesPaidEvent() {
        stubPaymentBill("PARK_ANNUAL", 2L, new BigDecimal("600.00"));
        new ChargeService(charges, codes, publisher).registerPayment(10L, me, new BigDecimal("600.00"), 1, null, me);
        assertEquals(List.of(new ChargePaidEvent(10L, "PARK_ANNUAL", 2L)), events);
        // 激活动作由停车模块监听事件完成，收费模块不再直接操作停车表
        verify(repo, never()).activate(any(), any(), any());
    }

    @Test void partialAnnualPaymentDoesNotPublishEvent() {
        stubPaymentBill("PARK_ANNUAL", 2L, new BigDecimal("600.00"));
        new ChargeService(charges, codes, publisher).registerPayment(10L, me, new BigDecimal("300.00"), 1, null, me);
        assertTrue(events.isEmpty());
    }

    @Test void singlePaymentPublishesPaidEvent() {
        stubPaymentBill("PARK_ENTRY", 20L, new BigDecimal("5.00"));
        new ChargeService(charges, codes, publisher).registerPayment(10L, me, new BigDecimal("5.00"), 1, null, me);
        assertEquals(List.of(new ChargePaidEvent(10L, "PARK_ENTRY", 20L)), events);
    }

    private void stubPaymentBill(String sourceType, long sourceId, BigDecimal amount) {
        var bill = Map.<String, Object>of("person_id", me, "charge_status", 0, "amount", amount,
                "source_type", sourceType, "source_id", sourceId);
        when(charges.findByIdForUpdate(10L)).thenReturn(bill);
        when(charges.findById(10L)).thenReturn(bill);
        when(charges.paidSumForUpdate(10L)).thenReturn(BigDecimal.ZERO);
    }

    @Test void refundsUseDistinctTransactionsAndSkipAnAlreadyRefundedBill() {
        var paid = Map.<String, Object>of("person_id", me, "charge_status", 2);
        var refunded = Map.<String, Object>of("person_id", me, "charge_status", 4);
        when(charges.findByIdForUpdate(10L)).thenReturn(paid, refunded);
        when(charges.findByIdForUpdate(11L)).thenReturn(paid);
        when(charges.findById(10L)).thenReturn(refunded);
        when(charges.findById(11L)).thenReturn(refunded);
        when(charges.paidSumForUpdate(10L)).thenReturn(new BigDecimal("5.00"));
        when(charges.paidSumForUpdate(11L)).thenReturn(new BigDecimal("8.00"));
        when(codes.next("TK")).thenReturn("TK-01", "TK-02");
        var service = new ChargeService(charges, codes, publisher);

        service.refundBill(10L, me);
        service.refundBill(11L, me);
        service.refundBill(10L, me);

        verify(charges).insertPayment("TK-01", 10L, me, new BigDecimal("-5.00"), 1, "REFUND-TK-01", me);
        verify(charges).insertPayment("TK-02", 11L, me, new BigDecimal("-8.00"), 1, "REFUND-TK-02", me);
        verify(charges).updateChargeStatus(10L, 4);
        verify(charges).updateChargeStatus(11L, 4);
    }

    @Test void paidAnnualEventActivatesPermitForOneYear() {
        service.onChargePaid(new ChargePaidEvent(10L, "PARK_ANNUAL", 2L));
        LocalDate start = LocalDate.now(zone);
        verify(repo).activate(2L, start, start.plusYears(1).minusDays(1));
    }

    @Test void paidEntryEventReleasesGate() {
        service.onChargePaid(new ChargePaidEvent(10L, "PARK_ENTRY", 20L));
        verify(repo).release(20L);
    }

    @Test void unrelatedBillEventDoesNotTouchParking() {
        service.onChargePaid(new ChargePaidEvent(10L, "METER", 3L));
        verify(repo, never()).activate(any(), any(), any());
        verify(repo, never()).release(anyLong());
    }

    @Test void financeCannotBillSelfServiceRecordsAgain() {
        when(charges.hasSelfServiceBill(20L)).thenReturn(true);
        assertThrows(BizException.class, () -> new ChargeService(charges, codes, publisher).generateByParking(20L, me, null));
        verify(charges, never()).findParking(anyLong());
    }

    @Test void invalidDateFiltersRejected() {
        assertThrows(BizException.class, () -> service.records(me, "bad", null, 1, 10));
        assertThrows(BizException.class, () -> service.records(me, "2026-12-01", "2026-11-01", 1, 10));
    }
}
