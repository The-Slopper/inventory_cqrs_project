package com.example.inventory.api;

import com.example.inventory.commands.AdjustStockCommand;
import com.example.inventory.commands.ReserveStockCommand;
import com.example.inventory.handlers.AdjustStockHandler;
import com.example.inventory.handlers.ReserveStockHandler;
import com.example.inventory.model.InventoryItem;
import com.example.inventory.queries.GetInventoryQuery;
import com.example.inventory.queries.ListLowStockQuery;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * REST controller for inventory operations.
 *
 * Routes commands to the write side and queries to the read side,
 * acting as a thin façade over the CQRS stack. Authentication is
 * enforced at the Spring Security filter level; any authenticated
 * user may access any store's inventory endpoints.
 */
@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private static final Logger log = LoggerFactory.getLogger(InventoryController.class);

    private final GetInventoryQuery getInventoryQuery;
    private final ListLowStockQuery listLowStockQuery;
    private final ReserveStockHandler reserveStockHandler;
    private final AdjustStockHandler adjustStockHandler;

    public InventoryController(GetInventoryQuery getInventoryQuery,
                               ListLowStockQuery listLowStockQuery,
                               ReserveStockHandler reserveStockHandler,
                               AdjustStockHandler adjustStockHandler) {
        this.getInventoryQuery = getInventoryQuery;
        this.listLowStockQuery = listLowStockQuery;
        this.reserveStockHandler = reserveStockHandler;
        this.adjustStockHandler = adjustStockHandler;
    }

    /**
     * Returns all inventory items for the given store.
     * Supports an optional {@code filter} query parameter for SKU/name search.
     *
     * @param storeId  the store identifier (path variable)
     * @param filter   optional SKU or display name filter
     * @param user     authenticated user (injected by Spring Security)
     */
    @GetMapping("/{storeId}")
    public ResponseEntity<List<InventoryItem>> getInventory(
            @PathVariable String storeId,
            @RequestParam(required = false) String filter,
            @AuthenticationPrincipal UserDetails user) {

        log.info("GET inventory for store={} by user={}", storeId, user.getUsername());
        List<InventoryItem> items = getInventoryQuery.execute(storeId, filter);
        return ResponseEntity.ok(items);
    }

    /**
     * Returns items below their reorder threshold for the given store.
     */
    @GetMapping("/{storeId}/low-stock")
    public ResponseEntity<List<InventoryItem>> getLowStock(
            @PathVariable String storeId,
            @AuthenticationPrincipal UserDetails user) {

        log.info("GET low-stock for store={} by user={}", storeId, user.getUsername());
        List<InventoryItem> items = listLowStockQuery.execute(storeId);
        return ResponseEntity.ok(items);
    }

    /**
     * Reserves stock for an order. Dispatches a {@link ReserveStockCommand}
     * to the command handler.
     */
    @PostMapping("/{storeId}/reserve")
    public ResponseEntity<Map<String, String>> reserveStock(
            @PathVariable String storeId,
            @Valid @RequestBody ReserveRequest request,
            @AuthenticationPrincipal UserDetails user) {

        log.info("POST reserve for store={} sku={} qty={} by user={}",
                storeId, request.sku(), request.qty(), user.getUsername());

        ReserveStockCommand command = new ReserveStockCommand(
                storeId, request.sku(), request.qty(), request.orderId());

        reserveStockHandler.handle(command);

        return ResponseEntity.ok(Map.of(
                "status", "RESERVED",
                "storeId", storeId,
                "sku", request.sku(),
                "qtyReserved", String.valueOf(request.qty()),
                "orderId", request.orderId()
        ));
    }

    /**
     * Adjusts stock (receipt or shrinkage). Dispatches an {@link AdjustStockCommand}.
     */
    @PostMapping("/{storeId}/adjust")
    public ResponseEntity<Map<String, String>> adjustStock(
            @PathVariable String storeId,
            @Valid @RequestBody AdjustRequest request,
            @AuthenticationPrincipal UserDetails user) {

        log.info("POST adjust for store={} sku={} delta={} by user={}",
                storeId, request.sku(), request.delta(), user.getUsername());

        AdjustStockCommand command = new AdjustStockCommand(
                storeId, request.sku(), request.delta(), request.reason());

        adjustStockHandler.handle(command);

        return ResponseEntity.ok(Map.of(
                "status", "ADJUSTED",
                "storeId", storeId,
                "sku", request.sku(),
                "delta", String.valueOf(request.delta())
        ));
    }

    // -------------------------------------------------------------------------
    // Exception handlers
    // -------------------------------------------------------------------------

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                "timestamp", Instant.now().toString(),
                "status", 404,
                "error", "Not Found",
                "message", ex.getMessage()
        ));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleBusinessError(IllegalStateException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                "timestamp", Instant.now().toString(),
                "status", 400,
                "error", "Bad Request",
                "message", ex.getMessage()
        ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "timestamp", Instant.now().toString(),
                "status", 500,
                "error", "Internal Server Error",
                "message", ex.getMessage(),
                "trace", ex.toString() + "\n" + stackTraceToString(ex)
        ));
    }

    private String stackTraceToString(Throwable t) {
        StringBuilder sb = new StringBuilder();
        for (StackTraceElement element : t.getStackTrace()) {
            sb.append("\tat ").append(element.toString()).append("\n");
        }
        return sb.toString();
    }

    // -------------------------------------------------------------------------
    // Request DTOs
    // -------------------------------------------------------------------------

    public record ReserveRequest(
            @jakarta.validation.constraints.NotBlank String sku,
            @jakarta.validation.constraints.Min(1) int qty,
            @jakarta.validation.constraints.NotBlank String orderId) {}

    public record AdjustRequest(
            @jakarta.validation.constraints.NotBlank String sku,
            int delta,
            @jakarta.validation.constraints.NotBlank String reason) {}
}
