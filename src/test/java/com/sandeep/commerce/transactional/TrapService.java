package com.sandeep.commerce.transactional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * M1-06 service under test. Registered as a Spring bean by TransactionalTrapsTest via @Import, so it
 * gets a transaction proxy like any real service.
 *
 * Keep @Transactional OFF this class: a class-level annotation gives every method a transaction and
 * hides traps 1 and 2. Annotate individual methods only.
 */
class TrapService {

    private final JdbcTemplate jdbcTemplate;
    private final TrapAuditService auditService;

    TrapService(JdbcTemplate jdbcTemplate, TrapAuditService auditService) {
        this.jdbcTemplate = jdbcTemplate;
        this.auditService = auditService;
    }

    /** Sanity check only: proves the proxy and the table work before any trap is tested. */
    @Transactional
    public boolean insertInTransaction(String label) {
        insert(label);
        return txActive();
    }

    // --- Trap 1: self-invocation ---

    /** No annotation. Calls the @Transactional method through `this`, so the proxy never sees the call. */
    public void selfInvocation(String label) {
        this.insertThenThrow(label);
    }

    /** Insert, measure and throw in one method, so the measurement belongs to the same call as the write. */
    @Transactional
    void insertThenThrow(String label) {
        lastTxActive = txActive();
        insert(label);
        throw new IllegalStateException("thrown after the insert");
    }

    // --- Trap 2: private vs package-private ---

    /** A private method cannot be called from outside, so the test reaches it through this wrapper. */
    public void callPrivate(String label) {
        privateInsertThenThrow(label);
    }

    /** 2a: the proxy is a subclass and cannot override a private method, so this annotation is ignored. */
    @Transactional
    private void privateInsertThenThrow(String label) {
        lastTxActive = txActive();
        insert(label);
        throw new IllegalStateException("thrown after the insert");
    }

    /** 2b: package-private. The proxy is generated in this package, so it can override and intercept it. */
    @Transactional
    void packagePrivateInsertThenThrow(String label) {
        lastTxActive = txActive();
        insert(label);
        throw new IllegalStateException("thrown after the insert");
    }

    // --- Trap 3: checked exceptions ---

    /** 3a: default rollback rules. A checked exception is not a rollback trigger, so the proxy commits. */
    @Transactional
    public void insertThenThrowChecked(String label) throws IOException {
        lastTxActive = txActive();
        insert(label);
        throw new IOException("checked, thrown after the insert");
    }

    /** 3b: the same method with rollbackFor, which tells the proxy to roll back for checked exceptions too. */
    @Transactional(rollbackFor = Exception.class)
    public void insertThenThrowCheckedWithRollbackFor(String label) throws IOException {
        lastTxActive = txActive();
        insert(label);
        throw new IOException("checked, thrown after the insert");
    }

    // --- Trap 4: REQUIRES_NEW ---

    /** Outer transaction inserts the order, calls the inner REQUIRES_NEW method on ANOTHER bean, then throws. */
    @Transactional
    public void placeOrderThenThrow(String orderLabel, String auditLabel) {
        lastTxActive = txActive();
        lastTxId = txId();
        insert(orderLabel);
        auditService.auditInNewTransaction(auditLabel);
        throw new IllegalStateException("outer throws after the inner call returned");
    }

    /** Control: the same shape, but the inner REQUIRES_NEW method is on THIS bean, so the call skips the proxy. */
    @Transactional
    public void placeOrderThenThrowSameBean(String orderLabel, String auditLabel) {
        lastTxActive = txActive();
        lastTxId = txId();
        insert(orderLabel);
        this.auditInNewTransactionSameBean(auditLabel);
        throw new IllegalStateException("outer throws after the inner call returned");
    }

    /** Reached only through `this` above, so REQUIRES_NEW is never read and this runs in the outer transaction. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void auditInNewTransactionSameBean(String label) {
        lastInnerTxId = txId();
        insert(label);
    }

    // --- Trap 5: swallowed exception in REQUIRED ---

    /**
     * Outer transaction inserts the order, calls an inner REQUIRED method on another bean that throws,
     * catches that exception and returns normally.
     */
    @Transactional
    public void placeOrderSwallowingInnerFailure(String orderLabel, String auditLabel) {
        lastCompletedNormally = false;
        lastTxActive = txActive();
        lastTxId = txId();
        insert(orderLabel);
        try {
            auditService.auditThenThrow(auditLabel);
        } catch (IllegalStateException swallowed) {
            // deliberately ignored: the trap is believing this keeps the transaction healthy
        }
        lastCompletedNormally = true;
    }

    /** True if the trap 5 outer method ran to its last line, so any exception came from the proxy's commit. */
    private Boolean lastCompletedNormally;

    Boolean lastCompletedNormally() {
        return lastCompletedNormally;
    }

    // --- result of the last trap method ---

    /**
     * A method that throws cannot return what it saw, so it records it here. Null until a trap method runs.
     * Read it with lastTxActive(), never as a field: the test holds the proxy, and the proxy object has its
     * own copy of this field that is never set.
     */
    private Boolean lastTxActive;

    Boolean lastTxActive() {
        return lastTxActive;
    }

    /** Transaction ids seen by the outer method and by a same-bean inner method. */
    private Long lastTxId;
    private Long lastInnerTxId;

    Long lastTxId() {
        return lastTxId;
    }

    Long lastInnerTxId() {
        return lastInnerTxId;
    }

    // --- helpers for the traps ---

    /** Inserts one row. Joins the thread's transaction if there is one, otherwise autocommits. */
    void insert(String label) {
        jdbcTemplate.update("INSERT INTO trap_log (label) VALUES (?)", label);
    }

    /** True only if a real database transaction is bound to this thread right now. */
    boolean txActive() {
        return TransactionSynchronizationManager.isActualTransactionActive();
    }

    /** Postgres transaction id. Same id in two methods means they share one physical transaction. */
    long txId() {
        return jdbcTemplate.queryForObject("SELECT txid_current()", Long.class);
    }
}
