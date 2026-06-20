# Architecture: cqrs-inventory

## CQRS Overview

Command Query Responsibility Segregation (CQRS) is an architectural pattern that separates read and write operations into distinct models. This allows each side to be independently scaled, optimized, and evolved.

```
                        ┌──────────────────────┐
                        │    REST Controller   │
                        └──────┬───────┬───────┘
                               │       │
                    Commands   │       │   Queries
                               │       │
              ┌────────────────▼─┐   ┌─▼──────────────────┐
              │   Command Bus    │   │     Query Bus        │
              │                  │   │                      │
              │  - ReserveStock  │   │  - GetInventory      │
              │  - AdjustStock   │   │  - ListLowStock      │
              │  - CreateItem    │   │  - GetReservations   │
              └────────┬─────────┘   └──────────┬───────────┘
                       │                         │
                       ▼                         ▼
              ┌──────────────────┐   ┌────────────────────────┐
              │   Write Model    │   │      Read Model         │
              │                  │   │                         │
              │  InventoryItem   │   │  InventoryView          │
              │  (normalized,    │   │  (denormalized,         │
              │   transactional) │   │   query-optimized)      │
              └────────┬─────────┘   └────────────────────────┘
                       │
                       │  emits
                       ▼
              ┌──────────────────┐
              │   Event Store    │
              │                  │
              │  StockReserved   │
              │  StockAdjusted   │
              │  ItemCreated     │
              └──────────────────┘
```

## Command Side

Commands represent **intent to change state**. Each command is handled by exactly one handler.

### Command Handler Contract

1. Validate the command (structural and business rule validation).
2. Load the aggregate from the write repository.
3. Apply the business operation (update aggregate state).
4. Persist the updated aggregate (write model).
5. Emit a domain event to the event store.
6. Return a success/failure result — **not** the aggregate itself.

### Optimistic Locking

The write model uses JPA `@Version` for optimistic locking. Under concurrent load:

```
Thread A: read item (version=5) → reserve 10 → write (version→6) ✓
Thread B: read item (version=5) → reserve 10 → write fails (stale) ✗ → retry
```

This prevents overselling without pessimistic row-level locks, keeping throughput high.

## Query Side

Queries express **information needs**. Query handlers are pure reads — they do not modify any state.

### Query Handler Contract

1. Validate the query parameters.
2. Load the view from the read repository.
3. Map to a DTO.
4. Return the DTO.

No side effects. No state mutations.

## Read vs Write Model Separation

| Concern | Write Model | Read Model |
|---------|-------------|------------|
| Normalization | Fully normalized | Denormalized / flat |
| Consistency | Strong (ACID) | Eventually consistent |
| Optimized for | Mutations | Projections / reporting |
| JPA usage | Full ORM lifecycle | `@Immutable` projections |
| Exposed by | Command handlers | Query handlers |

The two models **never share entity classes**. Sharing entity classes would couple the two sides and undermine the benefits of CQRS — a change to the read projection would risk impacting write-side invariants and vice versa.

## Event Sourcing

Domain events are the source of truth for all state changes:

- `ItemCreatedEvent` — new SKU registered at a store
- `StockReservedEvent` — quantity reserved for an order
- `StockReleasedEvent` — reservation cancelled or fulfilled
- `StockAdjustedEvent` — manual adjustment (receipt / shrinkage)

Events are immutable and append-only. The current state of any aggregate can be reconstructed by replaying its events from the beginning.

## Technology Decisions

### Spring Boot + Spring Data JPA

Spring Boot provides a mature, well-understood foundation. Spring Data JPA maps naturally to the repository pattern used on both the command and query sides.

### H2 (dev) / PostgreSQL (prod)

H2 is used in development and tests for zero-configuration setup. PostgreSQL is the production database, with full ACID support and row-level locking capabilities.

### Optimistic vs Pessimistic Locking

Optimistic locking (JPA `@Version`) is preferred over pessimistic locking (SELECT FOR UPDATE) because:

1. No lock contention under low concurrency.
2. No risk of deadlocks.
3. Works across JPA implementations without DB-specific SQL.

The trade-off is that under high concurrency, some commands will need to retry. The retry logic is handled by the caller (controller or service layer).
