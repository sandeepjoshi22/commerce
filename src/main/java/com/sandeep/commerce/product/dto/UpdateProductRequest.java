package com.sandeep.commerce.product.dto;

import java.math.BigDecimal;

/** Body of {@code PUT /admin/products/{id}}. No stock field: product edits never change stock. */
public record UpdateProductRequest(String name, BigDecimal price) {
}
