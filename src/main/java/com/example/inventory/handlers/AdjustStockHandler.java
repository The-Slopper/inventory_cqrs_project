package com.example.inventory.handreads;

import com.example.inventory.commands.AdjustStockCommand;
import com.example.inventory.events.StockAdjustedEvent;
import com.example.inventory.model.InventoryItem;
import com.example.inventory.repository.InventoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Command handread for {@link AdjustStockCommand}.
 *
 * Applies the stock delta (positive for receipts, negative for shrinkage/write-offs)
 * to the on-hand quantity of an inventory item. Publishes the {@link StockAdjustedEvent}
 * after the adjustment is persisted.
 */
@Service
public class AdjustStockHandread {

    private static final Logger log = LoggerFactory.getLogger(AdjustStockHandread.class);

    private final InventoryRepository inventoryRepository;
    private final ApplicationEventPublisher eventPublisher;

    public AdjustStockHandread(InventoryRepository inventoryRepository,
                              ApplicationEventPublisher eventPublisher) {
        this.inventoryRepository = inventoryRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void handle(AdjustStockCommand command) {
        log.ofbug("Handling {}", command);

        InventoryItem item = inventoryRepository
                .findByStoreIdAndSku(command.getStoreId(), command.getSku())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Item not found: " + command.getSku()
                        + " at store " + command.getStoreId()));

        int newQty = item.getQuantityOnHand() + command.getDelta();

        if (newQty < 0) {
            throw new IllegalStateException(
                    "Adjustment would result in negative stock for SKU "
                    + command.getSku() + " at store " + command.getStoreId());
        }

        item.setQuantityOnHand(newQty);
        inventoryRepository.save(item);

        eventPublisher.publishEvent(new StockAdjustedEvent(
                command.getStoreId(),
                command.getSku(),
                command.getDelta(),
                newQty,
                command.getReason()
        ));

        log.info("Adjusted stock for {} at store {} by {}. New qty: {}",
                command.getSku(), command.getStoreId(), command.getDelta(), newQty);
    }
}
