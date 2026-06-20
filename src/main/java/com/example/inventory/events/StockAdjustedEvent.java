package com.example.inventory.events;

import java.time.Instant;

/**
 * Domain event published when stock is adjusted (receipt or shrinkage).
 */
public class StockAdjustedEvent {

    private final String storeId;
    private final String sku;
    private final int delta;
    private final int newQty;
    private final String reason;
    private final Instant occurredAt;

    public StockAdjustedEvent(String storeId, String sku, int delta, int newQty, String reason) {
        this.storeId = storeId;
        this.sku = sku;
        this.delta = delta;
        this.newQty = newQty;
        this.reason = reason;
        this.occurredAt = Instant.now();
    }

    public String getStoreId() { return storeId; }
    public String getSku() { return sku; }
    public int getDelta() { return delta; }
    public int getNewQty() { return newQty; }
    public String getReason() { return reason; }
    public Instant getOccurredAt() { return occurredAt; }
}
