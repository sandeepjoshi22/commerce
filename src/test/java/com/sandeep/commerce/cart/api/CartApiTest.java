package com.sandeep.commerce.cart.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.springframework.jdbc.core.JdbcTemplate;

import static com.sandeep.commerce.support.TestJwts.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** M2-02 cart API. Seeded products (V1): 1 Keyboard 49.99, 2 Mouse 19.99, 3 Monitor 199.99. */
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

    @BeforeEach
    void emptyCarts() {
        jdbc.update("DELETE FROM cart_item");
    }

    @Test
    void setQuantityTwiceGivesTheSameCart() throws Exception {
        for (int i = 0; i < 2; i++) {
            mvc.perform(put("/cart/items/1").with(user("alice-id"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\": 2}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].quantity").value(2))
                    .andExpect(jsonPath("$.total").value(99.98));
        }
    }

    @Test
    void removeItemAndClear() throws Exception {
        mvc.perform(put("/cart/items/1").with(user("alice-id"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\": 1}"));
        mvc.perform(put("/cart/items/2").with(user("alice-id"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\": 1}"));

        mvc.perform(delete("/cart/items/1").with(user("alice-id")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Mouse"));

        mvc.perform(delete("/cart").with(user("alice-id")))
                .andExpect(status().isNoContent());
        mvc.perform(get("/cart").with(user("alice-id")))
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void eachUserSeesOnlyTheirOwnCart() throws Exception {
        mvc.perform(put("/cart/items/3").with(user("alice-id"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\": 1}"));

        mvc.perform(get("/cart").with(user("bob-id")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void cartNeedsALogin() throws Exception {
        mvc.perform(get("/cart"))
                .andExpect(status().isUnauthorized());
    }
}
