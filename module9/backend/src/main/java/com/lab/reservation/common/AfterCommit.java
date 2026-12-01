package com.lab.reservation.common;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Defer external effects until the surrounding transaction has committed. */
@lombok.extern.slf4j.Slf4j
public final class AfterCommit {
    private AfterCommit() {}
    private static void deliver(Runnable action) {
        try { action.run(); }
        catch (RuntimeException ex) { log.error("Post-commit delivery failed; business data remains committed", ex); }
    }
    public static void run(Runnable action) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            deliver(action);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { deliver(action); }
        });
    }
}
