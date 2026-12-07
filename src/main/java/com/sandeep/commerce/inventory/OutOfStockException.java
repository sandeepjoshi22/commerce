package com.sandeep.commerce.inventory;

/**
 * The product exists but does not have enough stock for the requested quantity.
 * An honest business answer, not a concurrency conflict: never retry it.
 */
public class OutOfStockException extends RuntimeException {

    private final Long productId;
    private final int requestedQty;

    public OutOfStockException(Long productId, int requestedQty) {
        super("Out of stock: product " + productId + ", requested " + requestedQty);
        this.productId = productId;
        this.requestedQty = requestedQty;
    }

    public Long getProductId() {
        return productId;
    }

    public int getRequestedQty() {
        return requestedQty;
    }
}
