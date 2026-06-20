# Technical Specification: cqrs-inventory

## 1. Introduction

This document specifies the technical design of the `cqrs-inventory` service. The service implements inventory management for a multi-store retail system using the Command Query Responsibility Segregation (CQRS) architectural pattern.

## 2. CQRS Fundamentals

CQRS separates the operations that **modify state** (commands) from the operations that **read state** (queries):

- **Commands** carry intent to change the system. They are imperative (`ReserveStock`, `AdjustStock`). A command handler validates the command, applies business rules, updates the write model, and emits domain events. Commands do **not** return domain data — they may return a success/failure acknowledgement only.
- **Queries** express an information need. They are interrogative (`GetInventory`, `ListLowStock`). A query handler reads from the read model and returns a data transfer object. Queries must **never** produce side effects — they do not mutate state.
- **Read model** and **write model** are independent. The write model is normalized, enforces invariants, and is optimized for transactional consistency. The read model is denormalized, query-optimized, and eventually consistent with the write model via domain events.

## 3. Domain

### 3.1 Aggregate: InventoryItem

An `InventoryItem` represents a single SKU at a single store location.

| Field | Type | Description |
|-------|------|-------------|
| `id` | `Long` | Surrogate primary key |
| `storeId` | `String` | Store identifier |
| `sku` | `String` | Stock-keeping unit |
| `quantityOnHand` | `int` | Current available quantity |
| `reorderThreshold` | `int` | Quantity at which reorder is triggered |
| `version` | `Long` | Optimistic lock version |

### 3.2 Commands

#### ReserveStockCommand

Reserves a quantity of a SKU at a store for a pending order.

```
ReserveStockCommand {
  storeId: String
  sku:     String
  qty:     int
  orderId: String
}
```

**Business rules:**
1. `qty` must be > 0.
2. `quantityOnHand - qty` must be >= 0 (no overselling).
3. Reservation is idempotent by `orderId`.

#### AdjustStockCommand

Records a stock receipt or shrinkage adjustment.

```
AdjustStockCommand {
  storeId: String
  sku:     String
  delta:   int     // positive = receipt, negative = shrinkage
  reason:  String
}
```

### 3.3 Queries

#### GetInventoryQuery

Returns current on-hand quantities for all items at a given store.

```
GetInventoryQuery {
  storeId: String
  skuFilter: String (optional)
}
```

Returns: `List<InventoryView>`

#### ListLowStockQuery

Returns items below their reorder threshold.

```
ListLowStockQuery {
  storeId: String
}
```

Returns: `List<InventoryView>`

## 4. Consistency Model

The write model uses **optimistic locking** (JPA `@Version`) to prevent lost updates under concurrent command execution. If two handlers attempt to reserve the same item simultaneously, one will succeed and the other will receive an `OptimisticLockException`, which is retried by the caller.

The read model is updated synchronously within the same transaction as the write model in this implementation (simplified; a production system would update the read model via event projection asynchronously).

## 5. Error Handling

All API errors are returned as structured JSON:

```json
{
  "timestamp": "2024-01-15T10:30:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Insufficient stock for SKU ABC123 at store S01"
}
```

HTTP status codes:

| Status | Meaning |
|--------|---------|
| 200 | Success |
| 400 | Validation failure or business rule violation |
| 404 | Item not found |
| 409 | Concurrent modification conflict |
| 500 | Unexpected server error |

## 6. Technology Stack

| Concern | Technology |
|---------|-----------|
| Framework | Spring Boot 3.2 |
| Persistence | Spring Data JPA / Hibernate |
| Database (dev) | H2 in-memory |
| Database (prod) | PostgreSQL 15 |
| Build | Maven |
| Java version | 17 |

## 7. Non-Functional Requirements

- **Throughput**: Handle 500 concurrent reservation requests per second per store.
- **Latency**: p99 < 50ms for queries, p99 < 100ms for commands.
- **Availability**: 99.9% uptime.
- **Audit**: All stock mutations recorded as immutable domain events.
