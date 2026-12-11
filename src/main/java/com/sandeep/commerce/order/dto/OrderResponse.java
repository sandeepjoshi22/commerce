package com.sandeep.commerce.order.dto;

import com.sandeep.commerce.order.domain.Order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** A placed order with the prices as they were at checkout. */
public record OrderResponse(Long id, String status, BigDecimal total, Instant createdAt, List<Line> lines) {

    public record Line(Long productId, String name, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
    }

    public static OrderResponse from(Order order) {
        var lines = order.getLines().stream()
                .map(l -> new Line(l.getProductId(), l.getProductName(), l.getUnitPrice(), l.getQuantity(), l.lineTotal()))
                .toList();
        return new OrderResponse(order.getId(), order.getStatus().code(), order.getTotal(), order.getCreatedAt(), lines);
    }
}
