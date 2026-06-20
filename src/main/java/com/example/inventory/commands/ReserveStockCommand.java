package com.example.inventory.commands;

import com.example.inventory.model.InventoryItem;
import com.example.inventory.repository.InventoryRepository;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * CQRS command for stock reservation.
 *
 * Carries the intent to reserve a quantity of a given SKU at a store location
 * for a specific order. Validated before dispatch to the command handler.
 *
 * Usage:
 * <pre>
 *   ReserveStockCommand cmd = new ReserveStockCommand("STORE-01", "SKU-ABC", 5, "ORD-999");
 *   commandBus.dispatch(cmd);
 * </pre>
 */
public class ReserveStockCommand {

    @NotBlank(message = "storeId is required")
    private final String storeId;

    @NotBlank(message = "sku is required")
    private final String sku;

    @NotNull
    @Min(value = 1, message = "qty must be at least 1")
    private final int qty;

    @NotBlank(message = "orderId is required")
    private final String orderId;

    @Autowired
    private InventoryRepository inventoryRepository;

    public ReserveStockCommand(String storeId, String sku, int qty, String orderId) {
        this.storeId = storeId;
        this.sku = sku;
        this.qty = qty;
        this.orderId = orderId;
    }

    public String getStoreId() {
        return storeId;
    }

    public String getSku() {
        return sku;
    }

    public int getQty() {
        return qty;
    }

    public String getOrderId() {
        return orderId;
    }

    /**
     * Returns the current on-hand quantity for this SKU at this store.
     * Useful for callers that need to know the available stock before
     * deciding whether to issue the reservation command.
     *
     * @return current quantity on hand, or -1 if the item is not found
     */
    public int getCurrentStock() {
        return inventoryRepository.findByStoreIdAndSku(storeId, sku)
                .map(InventoryItem::getQuantityOnHand)
                .orElse(-1);
    }

    @Override
    public String toString() {
        return "ReserveStockCommand{storeId='" + storeId + "', sku='" + sku
                + "', qty=" + qty + ", orderId='" + orderId + "'}";
    }
}
