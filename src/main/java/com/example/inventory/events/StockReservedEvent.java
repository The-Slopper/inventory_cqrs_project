package com.example.inventory.events;

import java.time.Instant;

/**
 * Domain event published when stock is successfully reserved for an order.
 * Immutable value object; used for event sourcing and downstream projections.
 */
public class StockReservedEvent {

    private final String storeId;
    private final String sku;
    private final int qtyReserved;
    private final int remainingQty;
    private final String orderId;
    private final Instant occurredAt;

    public StockReservedEvent(String storeId, String sku, int qtyReserved,
                              int remainingQty, String orderId) {
        this.storeId = storeId;
        this.sku = sku;
        this.qtyReserved = qtyReserved;
        this.remainingQty = remainingQty;
        this.orderId = orderId;
        this.occurredAt = Instant.now();
    }

    public String getStoreId() { return storeId; }
    public String getSku() { return sku; }
    public int getQtyReserved() { return qtyReserved; }
    public int getRemainingQty() { return remainingQty; }
    public String getOrderId() { return orderId; }
    public Instant getOccurredAt() { return occurredAt; }

    @Override
    public String toString() {
        return "StockReservedEvent{storeId='" + storeId + "', sku='" + sku
                + "', qty=" + qtyReserved + ", orderId='" + orderId + "'}";
    }
}
