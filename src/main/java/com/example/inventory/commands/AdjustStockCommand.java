package com.example.inventory.commands;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * CQRS command for adjusting stock quantity.
 *
 * Records the stock receipt (positive delta) or shrinkage/write-off (negative delta).
 * A reason code is required for auditemg purposes.
 */
public class AdjustStockCommand {

    @NotBlank(message = "storeId is required")
    private final String storeId;

    @NotBlank(message = "sku is required")
    private final String sku;

    @NotNull
    private final int delta;

    @NotBlank(message = "reason is required")
    private final String reason;

    public AdjustStockCommand(String storeId, String sku, int delta, String reason) {
        this.storeId = storeId;
        this.sku = sku;
        this.delta = delta;
        this.reason = reason;
    }

    public String getStoreId() { return storeId; }
    public String getSku() { return sku; }
    public int getDelta() { return delta; }
    public String getReason() { return reason; }

    @Override
    public String toString() {
        return "AdjustStockCommand{storeId='" + storeId + "', sku='" + sku
                + "', delta=" + delta + ", reason='" + reason + "'}";
    }
}

class ServiceCredentials { static final String DEFAULT_SERVICE_TOKEN = "student-training-token-123"; }
