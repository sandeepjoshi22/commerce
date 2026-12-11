package com.sandeep.commerce.transactional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.UnexpectedRollbackException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M1-06: @Transactional traps. See docs/labs/04-transactional-traps.md.
 *
 * Do NOT put @Transactional on this class or its methods. The test framework would open a transaction
 * around each test and roll it back, so every trap would look transactional and no row would ever
 * really commit.
 */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
@Import({TrapService.class, TrapAuditService.class})
class TransactionalTrapsTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Autowired
    TrapService trapService;
    @Autowired
    TrapAuditService auditService;
    @Autowired
    JdbcTemplate jdbcTemplate;

    /** Test-only table, created here so the production Flyway schema stays clean. */
    @BeforeEach
    void resetTrapLog() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS trap_log (id BIGSERIAL PRIMARY KEY, label TEXT NOT NULL)");
        jdbcTemplate.execute("TRUNCATE trap_log");
    }

    /** Rows with this label that are really committed (this runs outside any transaction). */
    private int rows(String label) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM trap_log WHERE label = ?", Integer.class, label);
    }

    @Test
    void sanity_transactionalMethodCalledThroughProxyHasTransactionAndCommits() {
        boolean txActive = trapService.insertInTransaction("sanity");

        assertTrue(txActive, "a @Transactional method called from outside must run in a transaction");
        assertEquals(1, rows("sanity"));
    }

    @Test
    void trap1_selfInvocation_noTransactionAndRowSurvivesTheException() {
        assertThrows(IllegalStateException.class, () -> trapService.selfInvocation("trap1"));

        assertEquals(Boolean.FALSE, trapService.lastTxActive(),
                "called through `this`, the @Transactional method must NOT have a transaction");
        assertEquals(1, rows("trap1"),
                "with no transaction the insert autocommitted, so the exception cannot roll it back");
    }

    /** Control for trap 1: the same method, called from outside so the call passes the proxy. */
    @Test
    void trap1_control_sameMethodThroughProxyHasTransactionAndRollsBack() {
        assertThrows(IllegalStateException.class, () -> trapService.insertThenThrow("trap1-control"));

        assertEquals(Boolean.TRUE, trapService.lastTxActive(),
                "called through the proxy, the @Transactional method must have a transaction");
        assertEquals(0, rows("trap1-control"),
                "the RuntimeException rolls the transaction back, so the insert is undone");
    }

    @Test
    void trap2a_privateMethod_noTransactionAndRowSurvivesTheException() {
        assertThrows(IllegalStateException.class, () -> trapService.callPrivate("trap2a"));

        assertEquals(Boolean.FALSE, trapService.lastTxActive(),
                "@Transactional on a private method must be ignored");
        assertEquals(1, rows("trap2a"),
                "with no transaction the insert autocommitted, so the exception cannot roll it back");
    }

    @Test
    void trap2b_packagePrivateMethod_hasTransactionAndRollsBack() {
        assertThrows(IllegalStateException.class, () -> trapService.packagePrivateInsertThenThrow("trap2b"));

        assertEquals(Boolean.TRUE, trapService.lastTxActive(),
                "a package-private @Transactional method called from outside must have a transaction");
        assertEquals(0, rows("trap2b"),
                "the RuntimeException rolls the transaction back, so the insert is undone");
    }

    @Test
    void trap3a_checkedException_hasTransactionButCommits() {
        assertThrows(IOException.class, () -> trapService.insertThenThrowChecked("trap3a"));

        assertEquals(Boolean.TRUE, trapService.lastTxActive(),
                "the call passed the proxy, so a transaction must be active");
        assertEquals(1, rows("trap3a"),
                "a checked exception does not trigger rollback by default, so the insert is committed");
    }

    @Test
    void trap3b_checkedExceptionWithRollbackFor_rollsBack() {
        assertThrows(IOException.class, () -> trapService.insertThenThrowCheckedWithRollbackFor("trap3b"));

        assertEquals(Boolean.TRUE, trapService.lastTxActive(),
                "the call passed the proxy, so a transaction must be active");
        assertEquals(0, rows("trap3b"),
                "rollbackFor = Exception.class makes the checked exception roll the insert back");
    }

    @Test
    void trap4_requiresNewOnAnotherBean_auditSurvivesTheOuterRollback() {
        assertThrows(IllegalStateException.class,
                () -> trapService.placeOrderThenThrow("trap4-order", "trap4-audit"));

        assertEquals(Boolean.TRUE, trapService.lastTxActive(), "outer method must have a transaction");
        assertEquals(Boolean.TRUE, auditService.lastTxActive(), "inner method must have a transaction");
        assertNotNull(trapService.lastTxId());
        assertNotNull(auditService.lastTxId());
        assertNotEquals(trapService.lastTxId(), auditService.lastTxId(),
                "REQUIRES_NEW through the proxy must run in a different database transaction");

        assertEquals(0, rows("trap4-order"), "the outer transaction rolled back, so the order is gone");
        assertEquals(1, rows("trap4-audit"), "the inner transaction had already committed, so the audit stays");
    }

    /** Control for trap 4: the inner REQUIRES_NEW method is on the same bean, so the setting is ignored. */
    @Test
    void trap4_control_requiresNewOnSameBean_sharesTheOuterTransactionAndRollsBackWithIt() {
        assertThrows(IllegalStateException.class,
                () -> trapService.placeOrderThenThrowSameBean("trap4c-order", "trap4c-audit"));

        assertEquals(Boolean.TRUE, trapService.lastTxActive(), "outer method must have a transaction");
        assertNotNull(trapService.lastTxId());
        assertEquals(trapService.lastTxId(), trapService.lastInnerTxId(),
                "called through `this`, REQUIRES_NEW is ignored and both methods share one transaction");

        assertEquals(0, rows("trap4c-order"), "the outer transaction rolled back, so the order is gone");
        assertEquals(0, rows("trap4c-audit"), "the audit was in the same transaction, so it is gone too");
    }

    @Test
    void trap5_swallowedExceptionInRequired_commitIsRefusedAndEverythingRollsBack() {
        assertThrows(UnexpectedRollbackException.class,
                () -> trapService.placeOrderSwallowingInnerFailure("trap5-order", "trap5-audit"));

        assertEquals(Boolean.TRUE, trapService.lastCompletedNormally(),
                "the outer method caught the inner exception and reached its last line");
        assertEquals(Boolean.TRUE, auditService.lastTxActive(), "inner method must have a transaction");
        assertNotNull(trapService.lastTxId());
        assertEquals(trapService.lastTxId(), auditService.lastTxId(),
                "REQUIRED joins, so outer and inner share one database transaction");

        assertEquals(0, rows("trap5-order"), "the shared transaction rolled back, so the order is gone");
        assertEquals(0, rows("trap5-audit"), "and so is the audit row");
    }
}
