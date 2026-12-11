package com.sandeep.commerce.transactional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * M1-06 second bean, for traps 4 and 5. The inner method must live on a different bean than the outer
 * one, otherwise the call is a self-invocation and never passes a proxy.
 */
class TrapAuditService {

    private final JdbcTemplate jdbcTemplate;

    TrapAuditService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // --- Trap 4: REQUIRES_NEW ---

    /** Pauses the caller's transaction and runs in a separate one, which commits when this method returns. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void auditInNewTransaction(String label) {
        lastTxActive = txActive();
        lastTxId = txId();
        insert(label);
    }

    // --- Trap 5: REQUIRED, throws ---

    /**
     * Default propagation (REQUIRED), so this joins the caller's transaction. When the exception leaves this
     * method, this bean's proxy cannot roll back a transaction it did not start, so it marks it rollback-only.
     */
    @Transactional
    public void auditThenThrow(String label) {
        lastTxActive = txActive();
        lastTxId = txId();
        insert(label);
        throw new IllegalStateException("inner throws after the insert");
    }

    // --- what the last inner method saw; read through the methods, never the fields (see TrapService) ---

    private Boolean lastTxActive;
    private Long lastTxId;

    Boolean lastTxActive() {
        return lastTxActive;
    }

    Long lastTxId() {
        return lastTxId;
    }

    // --- helpers for the traps ---

    void insert(String label) {
        jdbcTemplate.update("INSERT INTO trap_log (label) VALUES (?)", label);
    }

    boolean txActive() {
        return TransactionSynchronizationManager.isActualTransactionActive();
    }

    long txId() {
        return jdbcTemplate.queryForObject("SELECT txid_current()", Long.class);
    }
}
