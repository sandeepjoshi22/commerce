package com.sandeep.commerce.cart.dto;

import com.sandeep.commerce.cart.domain.CartItem;

import java.math.BigDecimal;
import java.util.List;

/** The cart with current product prices. Prices are not stored in the cart; M2-03 snapshots them into the order. */
public record CartResponse(List<Line> items, BigDecimal total) {

    public record Line(Long productId, String name, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
    }

    public static CartResponse of(List<CartItem> cartItems) {
        var lines = cartItems.stream()
                .map(item -> {
                    var product = item.getProduct();
                    var lineTotal = product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
                    return new Line(product.getId(), product.getName(), product.getPrice(), item.getQuantity(), lineTotal);
                })
                .toList();
        var total = lines.stream().map(Line::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartResponse(lines, total);
    }
}
