package com.sandeep.commerce.order.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static com.sandeep.commerce.support.TestJwts.admin;
import static com.sandeep.commerce.support.TestJwts.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * M2-03 {@code POST /orders}. Seeded products (V1): 1 Keyboard 49.99, 2 Mouse 19.99, 3 Monitor 199.99.
 * Stock and prices are reset to 10 and the seed prices before every test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class OrderApiTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        jdbc.update("DELETE FROM orders");   // cascades to order_line
        jdbc.update("DELETE FROM cart");     // cascades to cart_item
        jdbc.update("UPDATE product SET stock = 10");
        jdbc.update("UPDATE product SET name = 'Keyboard', price = 49.99 WHERE id = 1");
        jdbc.update("UPDATE product SET name = 'Mouse', price = 19.99 WHERE id = 2");
        jdbc.update("UPDATE product SET name = 'Monitor', price = 199.99 WHERE id = 3");
    }

    /** A1: lines snapshot name and price, stock goes down, the cart is emptied. */
    @Test
    void placesOrderFromCart() throws Exception {
        // Monitor added first, so the cart's own order (by cart item id) differs from product id order.
        setQuantity("alice-sub", 3, 1);
        setQuantity("alice-sub", 1, 2);

        placeOrder("alice-sub")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern("/orders/\\d+")))
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.total").value(299.97))
                .andExpect(jsonPath("$.createdAt").value(notNullValue()))
                .andExpect(jsonPath("$.lines.length()").value(2))
                .andExpect(jsonPath("$.lines[0].productId").value(1))
                .andExpect(jsonPath("$.lines[0].name").value("Keyboard"))
                .andExpect(jsonPath("$.lines[0].unitPrice").value(49.99))
                .andExpect(jsonPath("$.lines[0].quantity").value(2))
                .andExpect(jsonPath("$.lines[0].lineTotal").value(99.98))
                .andExpect(jsonPath("$.lines[1].productId").value(3))
                .andExpect(jsonPath("$.lines[1].quantity").value(1));

        assertThat(stock(1)).isEqualTo(8);
        assertThat(stock(3)).isEqualTo(9);
        assertThat(stock(2)).isEqualTo(10);
        assertThat(count("SELECT count(*) FROM orders WHERE owner_sub = 'alice-sub'")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM order_line")).isEqualTo(2);
        assertThat(cartItemCount("alice-sub")).isZero();
    }

    /** A2: one item short → 409 and nothing changes: no stock moved, no order, cart intact. */
    @Test
    void oneItemShortRollsBackEverything() throws Exception {
        setQuantity("alice-sub", 1, 2);
        setQuantity("alice-sub", 2, 1);
        setQuantity("alice-sub", 3, 5);
        // Stock drops after the items were added (the cart's stock check is only advisory).
        // Monitor (id 3) is decremented last, so items 1 and 2 were already decremented when it fails.
        jdbc.update("UPDATE product SET stock = 3 WHERE id = 3");

        placeOrder("alice-sub").andExpect(status().isConflict());

        assertThat(stock(1)).isEqualTo(10);
        assertThat(stock(2)).isEqualTo(10);
        assertThat(stock(3)).isEqualTo(3);
        assertThat(count("SELECT count(*) FROM orders")).isZero();
        assertThat(count("SELECT count(*) FROM order_line")).isZero();
        assertThat(cartItemCount("alice-sub")).isEqualTo(3);
    }

    /** A3: a user who never wrote to the cart has no cart row. */
    @Test
    void noCartIs409() throws Exception {
        placeOrder("alice-sub").andExpect(status().isConflict());

        assertThat(count("SELECT count(*) FROM orders")).isZero();
    }

    /** A4: the cart row exists but has no items. */
    @Test
    void emptyCartIs409() throws Exception {
        setQuantity("alice-sub", 1, 1);
        mvc.perform(delete("/cart/items/1").with(user("alice-sub"))).andExpect(status().isNoContent());

        placeOrder("alice-sub").andExpect(status().isConflict());

        assertThat(count("SELECT count(*) FROM orders")).isZero();
        assertThat(stock(1)).isEqualTo(10);
    }

    /** A6: Alice's checkout touches only Alice's cart; the order belongs to her token's sub. */
    @Test
    void ordersOnlyTheCallersCart() throws Exception {
        setQuantity("alice-sub", 1, 2);
        setQuantity("bob-sub", 2, 4);

        placeOrder("alice-sub").andExpect(status().isCreated());

        assertThat(jdbc.queryForList("SELECT owner_sub FROM orders", String.class)).containsExactly("alice-sub");
        assertThat(stock(1)).isEqualTo(8);
        assertThat(stock(2)).isEqualTo(10);
        assertThat(cartItemCount("bob-sub")).isEqualTo(1);
    }

    /** B1: a price change after checkout does not change the placed order. */
    @Test
    void orderKeepsThePricePaid() throws Exception {
        setQuantity("alice-sub", 1, 2);
        placeOrder("alice-sub").andExpect(status().isCreated());

        mvc.perform(put("/admin/products/1").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Keyboard\", \"price\": 59.99}"))
                .andExpect(status().isOk());

        Map<String, Object> line = jdbc.queryForMap("SELECT product_name, unit_price FROM order_line");
        assertThat((BigDecimal) line.get("unit_price")).isEqualByComparingTo("49.99");
        assertThat(jdbc.queryForObject("SELECT total FROM orders", BigDecimal.class)).isEqualByComparingTo("99.98");
        assertThat(jdbc.queryForObject("SELECT price FROM product WHERE id = 1", BigDecimal.class))
                .isEqualByComparingTo("59.99");
    }

    private void setQuantity(String sub, long productId, int quantity) throws Exception {
        mvc.perform(put("/cart/items/" + productId).with(user(sub))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\": " + quantity + "}"))
                .andExpect(status().isOk());
    }

    private ResultActions placeOrder(String sub) throws Exception {
        return mvc.perform(post("/orders").with(user(sub)));
    }

    private int stock(long productId) {
        return jdbc.queryForObject("SELECT stock FROM product WHERE id = ?", Integer.class, productId);
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    private int cartItemCount(String sub) {
        List<Integer> counts = jdbc.queryForList("""
                SELECT count(*)::int FROM cart_item ci JOIN cart c ON c.id = ci.cart_id WHERE c.owner_sub = ?
                """, Integer.class, sub);
        return counts.getFirst();
    }
}
