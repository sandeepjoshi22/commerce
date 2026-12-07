package com.sandeep.commerce;

import com.sandeep.commerce.inventory.InventoryService;
import com.sandeep.commerce.inventory.Product;
import com.sandeep.commerce.inventory.ProductRepository;
import com.sandeep.commerce.inventory.RetryingOrderPlacer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.SQLException;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class OversellTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Autowired
    InventoryService inventoryService;
    @Autowired
    ProductRepository productRepository;
    @Autowired
    JdbcTemplate jdbcTemplate;

    private static final long PRODUCT_ID = 1L;
    private static final int INITIAL_STOCK = 10;
    private static final Set<String> KNOWN_STRATEGIES = Set.of(
            "optimistic", "pessimistic", "atomic",
            "readUncommitted", "readCommitted", "repeatableRead", "serializable");
    /** Levels where Postgres lets the second writer overwrite, so oversell is the expected outcome. */
    private static final Set<String> LOST_UPDATE_EXPECTED = Set.of("readUncommitted", "readCommitted");

    @BeforeEach
    void resetStock() {
        jdbcTemplate.update("UPDATE product SET stock = ? WHERE id = ?", INITIAL_STOCK, PRODUCT_ID);
    }

    @ParameterizedTest(name = "{0} threads={1} maxAttempts={2}")
    @CsvSource({
            //"optimistic,  100, 1",   // demand far above stock, no retry
            //"optimistic,   10, 1",   // demand equals stock, no retry
            //"optimistic,   10, 3",
            //"optimistic,   10, 10",
           // "optimistic,  100, 10",
            //"pessimistic,  10, 1",
           // "pessimistic, 100, 1",
            "atomic,       10, 1",   // M1-02: single conditional UPDATE, no retry
            "atomic,      100, 1",
            // M1-05: naive read-modify-write at each isolation level. maxAttempts=1 means no retry.
            // Disabled on purpose: re-enable only with @Version commented out on Product. With it on, these
            // rows measure optimistic locking, not the isolation level. See docs/labs/03-isolation-levels.md.
//            "readUncommitted,  10, 1",
//            "readUncommitted, 100, 1",
//            "readCommitted,    10, 1",
//            "readCommitted,   100, 1",
//            "repeatableRead,   10, 1",
//            "repeatableRead,  100, 1",
//            "serializable,     10, 1",
//            "serializable,    100, 1",
    })
    void doesNotOversellUnderConcurrency(String strategy, int threads, int maxAttempts) throws Exception {
        // A typo in a row would otherwise fall through to the optimistic branch and look like a real result.
        assertTrue(KNOWN_STRATEGIES.contains(strategy), "unknown strategy: " + strategy);
        RetryingOrderPlacer orderPlacer = new RetryingOrderPlacer(inventoryService, maxAttempts);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger attempts = new AtomicInteger();
        Map<String, LongAdder> failures = new ConcurrentHashMap<>();

        long startedAt = System.nanoTime();
        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    switch (strategy) {
                        case "pessimistic" -> {
                            inventoryService.placeOrderWithLock(PRODUCT_ID, 1);
                            attempts.incrementAndGet();
                        }
                        case "atomic" -> {
                            // TODO(M1-02): you write InventoryService.placeOrderAtomic(Long, int);
                            inventoryService.placeOrderAtomic(PRODUCT_ID, 1);
                            attempts.incrementAndGet();
                        }
                        case "readUncommitted" -> {
                            inventoryService.placeOrderReadUncommitted(PRODUCT_ID, 1);
                            attempts.incrementAndGet();
                        }
                        case "readCommitted" -> {
                            inventoryService.placeOrderReadCommitted(PRODUCT_ID, 1);
                            attempts.incrementAndGet();
                        }
                        case "repeatableRead" ->
                            // Goes through the retry wrapper; with maxAttempts=1 it is a single plain call.
                                attempts.addAndGet(orderPlacer.placeOrderRepeatableRead(PRODUCT_ID, 1));
                        case "serializable" -> attempts.addAndGet(orderPlacer.placeOrderSerializable(PRODUCT_ID, 1));
                        default -> attempts.addAndGet(orderPlacer.placeOrder(PRODUCT_ID, 1));
                    }
                    successes.incrementAndGet();
                } catch (Exception e) {
                    failures.computeIfAbsent(failureKey(e), k -> new LongAdder()).increment();
                }
                return null;
            });
        }

        ready.await();          // wait until every thread is lined up
        start.countDown();
        pool.shutdown();

        assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS), "tasks didn't finish");
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);

        Product product = productRepository.findById(PRODUCT_ID).orElseThrow();
        int sold = successes.get();
        int finalStock = product.getStock();
        int oversold = sold + finalStock - INITIAL_STOCK;

        System.out.printf("%s threads=%d maxAttempts=%d successes=%d finalStock=%d oversold=%d "
                        + "attemptsBySuccesses=%d elapsedMs=%d failures=%s%n",
                strategy, threads, maxAttempts, sold, finalStock, oversold,
                attempts.get(), elapsedMs, new TreeMap<>(failures));

        assertTrue(finalStock >= 0, "stock went negative: " + finalStock);
        if (LOST_UPDATE_EXPECTED.contains(strategy)) {
            // M1-05: these levels do not stop the lost update, so oversell is the expected result, not a
            // test failure. Read the oversold number from the printed line. Only "undersold" would be a bug.
            assertTrue(oversold >= 0, "sold + finalStock fell below initial stock: " + oversold);
        } else {
            assertEquals(INITIAL_STOCK, sold + finalStock,
                    "sold + finalStock must equal initial stock; oversold by " + oversold);
        }
    }

    /** Exception class, plus the database SQLState when there is one (40001 = serialization failure). */
    private static String failureKey(Throwable e) {
        Throwable t = e;
        for (int depth = 0; t != null && depth < 20; depth++, t = t.getCause()) {
            if (t instanceof SQLException sql && sql.getSQLState() != null) {
                return e.getClass().getSimpleName() + "[" + sql.getSQLState() + "]";
            }
        }
        return e.getClass().getSimpleName();
    }
}
