package com.sandeep.commerce.product.api;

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

import static com.sandeep.commerce.support.TestJwts.admin;
import static com.sandeep.commerce.support.TestJwts.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** M2-02 product API. Seeded products (V1): 1 Keyboard 49.99, 2 Mouse 19.99, 3 Monitor 199.99. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ProductApiTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Autowired
    MockMvc mvc;

    @Test
    void anyLoggedInUserCanListProducts() throws Exception {
        mvc.perform(get("/products").with(user("alice-id")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Keyboard"));
    }

    @Test
    void unknownProductIs404() throws Exception {
        mvc.perform(get("/products/999").with(user("alice-id")))
                .andExpect(status().isNotFound());
    }

    @Test
    void onlyAdminCanCreateProducts() throws Exception {
        var body = """
                {"name": "Webcam", "price": 59.90, "stock": 5}
                """;
        mvc.perform(post("/products").with(user("alice-id")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(post("/products").with(admin()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.name").value("Webcam"));
    }
}
