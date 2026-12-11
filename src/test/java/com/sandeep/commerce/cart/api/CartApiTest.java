package com.sandeep.commerce.cart.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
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

import static com.sandeep.commerce.support.TestJwts.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** M2-02 cart API. Seeded products (V1): 1 Keyboard, 2 Mouse, 3 Monitor, stock 10 each. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class CartApiTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    LoggingSystem loggingSystem;

    @BeforeEach
    void emptyCarts() {
        jdbc.update("DELETE FROM cart");   // cascades to cart_item
    }

    @Test
    void aliceSeesExactlyHerItems() throws Exception {
        setQuantity("alice-sub", 1, 2).andExpect(status().isOk());
        setQuantity("alice-sub", 3, 1).andExpect(status().isOk());

        mvc.perform(get("/cart").with(user("alice-sub")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].productId").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Keyboard"))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[1].productId").value(3))
                .andExpect(jsonPath("$.items[1].quantity").value(1));
    }

    @Test
    void bobGetsAnEmptyCartNeverAlices() throws Exception {
        setQuantity("alice-sub", 1, 2).andExpect(status().isOk());

        mvc.perform(get("/cart").with(user("bob-sub")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void bobCannotDeleteFromAlicesCart() throws Exception {
        setQuantity("alice-sub", 1, 2).andExpect(status().isOk());

        mvc.perform(delete("/cart/items/1").with(user("bob-sub")))
                .andExpect(status().isNoContent());

        mvc.perform(get("/cart").with(user("alice-sub")))
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void sameSetQuantityTwiceLeavesOneRow() throws Exception {
        setQuantity("alice-sub", 2, 3).andExpect(status().isOk());
        setQuantity("alice-sub", 2, 3).andExpect(status().isOk());

        var rows = jdbc.queryForList("""
                SELECT ci.quantity FROM cart_item ci JOIN cart c ON c.id = ci.cart_id
                WHERE c.owner_sub = 'alice-sub' AND ci.product_id = 2
                """, Integer.class);
        assertThat(rows).containsExactly(3);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cart WHERE owner_sub = 'alice-sub'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void quantityAboveStockIs409() throws Exception {
        setQuantity("alice-sub", 1, 11).andExpect(status().isConflict());
    }

    @Test
    void unknownProductIs404() throws Exception {
        setQuantity("alice-sub", 999, 1).andExpect(status().isNotFound());
    }

    @Test
    void deleteIsIdempotent() throws Exception {
        setQuantity("alice-sub", 1, 1).andExpect(status().isOk());

        mvc.perform(delete("/cart/items/1").with(user("alice-sub"))).andExpect(status().isNoContent());
        mvc.perform(delete("/cart/items/1").with(user("alice-sub"))).andExpect(status().isNoContent());

        mvc.perform(get("/cart").with(user("alice-sub")))
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    /** Not an assertion: prints the SQL Hibernate runs for one GET /cart with 3 items (input for M2-06). */
    @Test
    void sqlForGetCartWithThreeItems() throws Exception {
        setQuantity("alice-sub", 1, 1).andExpect(status().isOk());
        setQuantity("alice-sub", 2, 1).andExpect(status().isOk());
        setQuantity("alice-sub", 3, 1).andExpect(status().isOk());

        System.out.println(">>> GET /cart with 3 items: SQL starts");
        loggingSystem.setLogLevel("org.hibernate.SQL", LogLevel.DEBUG);
        try {
            mvc.perform(get("/cart").with(user("alice-sub")))
                    .andExpect(jsonPath("$.items.length()").value(3));
        } finally {
            loggingSystem.setLogLevel("org.hibernate.SQL", null);
        }
        System.out.println(">>> GET /cart with 3 items: SQL ends");
    }

    @Test
    void cartNeedsALogin() throws Exception {
        mvc.perform(get("/cart")).andExpect(status().isUnauthorized());
    }

    private ResultActions setQuantity(String sub, long productId, int quantity) throws Exception {
        return mvc.perform(put("/cart/items/" + productId).with(user(sub))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\": " + quantity + "}"));
    }
}
