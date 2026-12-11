package com.sandeep.commerce.cart.dto;

import java.util.List;

/** The caller's cart. No prices: M2-03 reads current prices and snapshots them into the order. */
public record CartResponse(List<Item> items) {

    public record Item(Long productId, String name, int quantity) {
    }
}
