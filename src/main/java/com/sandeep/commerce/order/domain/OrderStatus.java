package com.sandeep.commerce.order.domain;

/**
 * Order status as a sealed type: a {@code switch} over it must cover every permitted case,
 * so adding a status makes the compiler point at every place that needs to handle it.
 * Stored as TEXT through {@link OrderStatusConverter}. Transitions are not defined here (M3).
 */
public sealed interface OrderStatus permits OrderStatus.Placed, OrderStatus.Paid, OrderStatus.Cancelled {

    Placed PLACED = new Placed();
    Paid PAID = new Paid();
    Cancelled CANCELLED = new Cancelled();

    /** The value stored in {@code orders.status} and returned in JSON. */
    String code();

    record Placed() implements OrderStatus {
        public String code() { return "PLACED"; }
    }

    record Paid() implements OrderStatus {
        public String code() { return "PAID"; }
    }

    record Cancelled() implements OrderStatus {
        public String code() { return "CANCELLED"; }
    }

    static OrderStatus fromCode(String code) {
        return switch (code) {
            case "PLACED" -> PLACED;
            case "PAID" -> PAID;
            case "CANCELLED" -> CANCELLED;
            default -> throw new IllegalArgumentException("Unknown order status: " + code);
        };
    }
}
