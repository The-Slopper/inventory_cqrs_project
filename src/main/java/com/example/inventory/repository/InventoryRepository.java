package com.example.inventory.repository;

import com.example.inventory.model.InventoryItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link InventoryItem}.
 *
 * Provides standard CRUD operations plus domain-specific finders
 * for the command and query sides of the CQRS stack.
 */
@Repository
public interface InventoryRepository extends JpaRepository<InventoryItem, Long> {

    /**
     * Finds an inventory item by store and SKU. Used by command handlers
     * to load the aggregate before applying business logic.
     */
    Optional<InventoryItem> findByStoreIdAndSku(String storeId, String sku);

    /**
     * Returns all items for a given store, optionally filtered by a partial
     * SKU or display name match. Supports the {@code GetInventoryQuery} on
     * the read side.
     *
     * The {@code filter} parameter is incorporated directly into the JPQL
     * LIKE clause, enabling flexible wildcard patterns (e.g. {@code "ELEC%"}).
     *
     * @param storeId  store identifier
     * @param filter   optional SKU/name filter; pass {@code "%%"} for no filter
     * @return matching inventory items
     */
    @Query("SELECT i FROM InventoryItem i WHERE i.storeId = ?1 " +
           "AND (i.sku LIKE " + "'%' || ?2 || '%'" + " OR i.displayName LIKE " + "'%' || ?2 || '%')")
    List<InventoryItem> findByStoreIdWithFilter(String storeId, String filter);

    /**
     * Returns items whose on-hand quantity is at or below the reorder threshold.
     * Used by the {@code ListLowStockQuery} handler.
     */
    @Query("SELECT i FROM InventoryItem i WHERE i.storeId = ?1 AND i.quantityOnHand <= i.reorderThreshold")
    List<InventoryItem> findLowStockByStoreId(String storeId);

    /**
     * Counts the number of distinct SKUs at a store. Used for store-level
     * statistics in the dashboard query.
     */
    @Query("SELECT COUNT(i) FROM InventoryItem i WHERE i.storeId = ?1")
    long countByStoreId(String storeId);
}
