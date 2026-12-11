package com.sandeep.commerce.cart.dto;

/** Body of {@code PUT /cart/items/{productId}}: the quantity to set, not to add. */
public record SetQuantityRequest(int quantity) {
}
