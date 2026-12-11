package com.sandeep.commerce.order.service;

import com.sandeep.commerce.cart.service.CartService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * M2-03 checkout under concurrency, called on the service directly (like OversellTest).
 * Each scenario repeats {@link #ROUNDS} times, because one passing round may just mean the threads never overlapped.
 * Seeded products (V1): 1 Keyboard, 3 Monitor.
 */
@SpringBootTest
@Testcontainers
class OrderConcurrencyTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    private static final int ROUNDS = 20;
    private static final long KEYBOARD = 1L;
    private static final long MONITOR = 3L;

    @Autowired
    OrderService orderService;

    @Autowired
    CartService cartService;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        resetData();
    }

    /**
     * C1 double submit: the same user checks out twice at the same moment.
     * Must be: exactly one order, stock down by 2 (not 4), the other call refused as "cart empty".
     */
    @Test
    void doubleSubmitPlacesOneOrder() throws Exception {
        List<Integer> ordersPerRound = new ArrayList<>();
        List<Integer> stockPerRound = new ArrayList<>();
        Map<String, LongAdder> outcomes = new ConcurrentHashMap<>();

        for (int round = 0; round < ROUNDS; round++) {
            resetData();
            cartService.setQuantity("alice-sub", KEYBOARD, 2);

            runTogether(outcomes,
                    () -> orderService.placeOrder("alice-sub"),
                    () -> orderService.placeOrder("alice-sub"));

            ordersPerRound.add(count("SELECT count(*) FROM orders"));
            stockPerRound.add(stock(KEYBOARD));
        }

        System.out.printf(">>> C1 double submit, %d rounds: orders per round %s, keyboard stock per round %s, outcomes %s%n",
                ROUNDS, ordersPerRound, stockPerRound, new TreeMap<>(outcomes));

        assertThat(ordersPerRound).as("orders per round").containsOnly(1);
        assertThat(stockPerRound).as("keyboard stock per round").containsOnly(8);
    }

    /**
     * C2 no deadlock: Alice added monitor then keyboard, Bob keyboard then monitor; both check out at once.
     * Must be: both orders succeed every round, no 40P01.
     */
    @Test
    void overlappingCartsDoNotDeadlock() throws Exception {
        List<Integer> ordersPerRound = new ArrayList<>();
        Map<String, LongAdder> outcomes = new ConcurrentHashMap<>();

        for (int round = 0; round < ROUNDS; round++) {
            resetData();
            cartService.setQuantity("alice-sub", MONITOR, 1);
            cartService.setQuantity("alice-sub", KEYBOARD, 1);
            cartService.setQuantity("bob-sub", KEYBOARD, 1);
            cartService.setQuantity("bob-sub", MONITOR, 1);

            runTogether(outcomes,
                    () -> orderService.placeOrder("alice-sub"),
                    () -> orderService.placeOrder("bob-sub"));

            ordersPerRound.add(count("SELECT count(*) FROM orders"));
        }

        System.out.printf(">>> C2 overlapping carts, %d rounds: orders per round %s, outcomes %s%n",
                ROUNDS, ordersPerRound, new TreeMap<>(outcomes));

        assertThat(ordersPerRound).as("orders per round").containsOnly(2);
        assertThat(outcomes).as("outcomes").containsOnlyKeys("ok");
    }

    /** Starts every task at the same moment and records each outcome: "ok", "409", or the exception class. */
    private void runTogether(Map<String, LongAdder> outcomes, Runnable... tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.length);
        CountDownLatch ready = new CountDownLatch(tasks.length);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (Runnable task : tasks) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    String outcome;
                    try {
                        task.run();
                        outcome = "ok";
                    } catch (ResponseStatusException e) {
                        outcome = String.valueOf(e.getStatusCode().value());
                    } catch (RuntimeException e) {
                        outcome = e.getClass().getSimpleName();
                    }
                    outcomes.computeIfAbsent(outcome, k -> new LongAdder()).increment();
                    return null;
                }));
            }
            ready.await();
            start.countDown();
            for (Future<?> f : futures) {
                f.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private void resetData() {
        jdbc.update("DELETE FROM orders");   // cascades to order_line
        jdbc.update("DELETE FROM cart");     // cascades to cart_item
        jdbc.update("UPDATE product SET stock = 10");
    }

    private int stock(long productId) {
        return jdbc.queryForObject("SELECT stock FROM product WHERE id = ?", Integer.class, productId);
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }
}
