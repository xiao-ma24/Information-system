package com.lab.reservation.common;
import com.lab.reservation.entity.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.transaction.support.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
class GlobalRulesTest {
    @AfterEach void cleanup() { TransactionSynchronizationManager.clear(); }
    @Test void strictDateAndTime() {
        for (String date : new String[]{"2026-02-30", "2026-2-01", "", null})
            assertThrows(BusinessException.class, () -> ReservationRules.date(date));
        for (String time : new String[]{"24:00", "09:60", "9:00", "09:00:00", null})
            assertThrows(BusinessException.class, () -> ReservationRules.time(time));
        assertDoesNotThrow(() -> ReservationRules.interval("09:00", "10:00"));
        assertThrows(BusinessException.class, () -> ReservationRules.interval("10:00", "09:00"));
        assertThrows(BusinessException.class, () -> ReservationRules.interval("10:00", "10:00"));
    }
    @Test void closedAndMaintenanceLabsAreRejected() {
        Lab lab = new Lab(); lab.setOpenTime("08:00"); lab.setCloseTime("22:00");
        for (String status : new String[]{"closed", "maintenance"}) {
            lab.setStatus(status);
            assertEquals(ErrorCode.LAB_CLOSED.getCode(), assertThrows(BusinessException.class,
                () -> ReservationRules.validate(lab, BusinessTime.today().plusDays(1).toString(), "09:00", "10:00")).getCode());
        }
    }
    @Test void yesterdayAndOutsideOpeningHoursAreRejected() {
        Lab lab = new Lab(); lab.setStatus("open"); lab.setOpenTime("08:00"); lab.setCloseTime("22:00");
        assertThrows(BusinessException.class, () -> ReservationRules.validate(lab,
            BusinessTime.today().minusDays(1).toString(), "09:00", "10:00"));
        assertThrows(BusinessException.class, () -> ReservationRules.validate(lab,
            BusinessTime.today().plusDays(1).toString(), "07:00", "09:00"));
        assertDoesNotThrow(() -> ReservationRules.validate(lab,
            BusinessTime.today().plusDays(1).toString(), "08:00", "22:00"));
    }
    @Test void effectsWaitUntilCommitAndAreNotSentOnRollback() {
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        AtomicInteger sent = new AtomicInteger();
        AfterCommit.run(sent::incrementAndGet);
        assertEquals(0, sent.get());
        TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
        assertEquals(0, sent.get());
        TransactionSynchronizationManager.clearSynchronization();
        TransactionSynchronizationManager.initSynchronization();
        AfterCommit.run(sent::incrementAndGet);
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        assertEquals(1, sent.get());
    }
    @Test void invalidInputIsNotAnInternalError() {
        assertEquals(400, new GlobalExceptionHandler().handleInvalidInput(new Exception()).getCode());
    }
}
