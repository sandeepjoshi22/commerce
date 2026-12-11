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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** M2-02 product API. Seeded products (V1): 1 Keyboard 49.99, 2 Mouse 19.99, 3 Monitor 199.99, stock 10 each. */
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
        mvc.perform(get("/products").with(user("alice-sub")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Keyboard"));
    }

    @Test
    void pageSizeIsCappedAt50() throws Exception {
        mvc.perform(get("/products?size=1000").with(user("alice-sub")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(50));
    }

    @Test
    void unknownProductIs404() throws Exception {
        mvc.perform(get("/products/999").with(user("alice-sub")))
                .andExpect(status().isNotFound());
    }

    @Test
    void userCannotCreateProducts() throws Exception {
        mvc.perform(post("/admin/products").with(user("alice-sub"))
                        .contentType(MediaType.APPLICATION_JSON).content(webcam()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCreatesProductWith201AndLocation() throws Exception {
        mvc.perform(post("/admin/products").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(webcam()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.matchesPattern("/products/\\d+")))
                .andExpect(jsonPath("$.name").value("Webcam"))
                .andExpect(jsonPath("$.stock").value(5));
    }

    @Test
    void updateChangesNameAndPriceButNotStock() throws Exception {
        // "stock" in the body has no field to land in: UpdateProductRequest has none.
        mvc.perform(put("/admin/products/2").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Wireless Mouse", "price": 24.99, "stock": 0}
                                """))
                .andExpect(status().isOk());

        mvc.perform(get("/products/2").with(user("alice-sub")))
                .andExpect(jsonPath("$.name").value("Wireless Mouse"))
                .andExpect(jsonPath("$.price").value(24.99))
                .andExpect(jsonPath("$.stock").value(10));
    }

    @Test
    void updateUnknownProductIs404() throws Exception {
        mvc.perform(put("/admin/products/999").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Nothing", "price": 1.00}
                                """))
                .andExpect(status().isNotFound());
    }

    private static String webcam() {
        return """
                {"name": "Webcam", "price": 59.90, "stock": 5}
                """;
    }
}
