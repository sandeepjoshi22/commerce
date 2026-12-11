package com.sandeep.commerce.product.dto;

import java.math.BigDecimal;

/** Body of {@code POST /products} and {@code PUT /products/{id}}. Validation comes in M2-04. */
public record ProductRequest(String name, BigDecimal price, int stock) {
}
