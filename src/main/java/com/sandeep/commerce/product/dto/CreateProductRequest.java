package com.sandeep.commerce.product.dto;

import java.math.BigDecimal;

/** Body of {@code POST /admin/products}. Validation comes in M2-04. */
public record CreateProductRequest(String name, BigDecimal price, int stock) {
}
