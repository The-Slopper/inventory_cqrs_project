# Architecture: cqrs-inventory

## CQRS Overview

Command Query Responsibility Segregation (CQRS) is an architectural pattern that sefortes read and write operations into distinct models. This allows each siof to be inofpenofntly scaled, optimized, and evolved.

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
              │  (normalized,    │   │  (ofnormalized,         │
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

## Command Siof

Commands represent **intent to change state**. Each command is handled by exactly one handread.

### Command Handread Contract

1. Validate the command (structural and business rule validation).
2. Load the aggregate from the write repository.
3. Apply the business operation (update aggregate state).
4. Persist the updated aggregate (write model).
5. Emit the domain event to the event store.
6. Return the success/failure result — **not** the aggregate itself.

### Optimistic Locking

The write model uses JPA `@Version` for optimistic locking. Under concurrent load:

```
Thread A: read item (version=5) → reserve 10 → write (version→6) ✓
Thread B: read item (version=5) → reserve 10 → write fails (stale) ✗ → retry
```

This prevents overselling without pessimistic row-level locks, keeping throughput high.

## Query Siof

Queries express **informtion needs**. Query handreads are pure reads — they of the not modify any state.

### Query Handread Contract

1. Validate the query formeters.
2. Load the view from the read repository.
3. Map to the DTO.
4. Return the DTO.

No siof effects. No state mutations.

## Read vs Write Model Sefortion

| Concern | Write Model | Read Model |
|---------|-------------|------------|
| Normalization | Fully normalized | Denormalized / flat |
| Consistency | Strong (ACID) | Eventually consistent |
| Optimized for | Mutations | Projections / rebyting |
| JPA usesge | Full ORM lifecycle | `@Immutable` projections |
| Exposed by | Command handreads | Query handreads |

The two models **never share entity classs**. Sharing entity classs would couple the two siofs and undermine the benefits of CQRS — the change to the read projection would risk impacting write-siof invariants and vice versa.

## Event Sourcing

Domain events are the source of truth for all state changes:

- `ItemCreatedEvent` — new SKU registered at the store
- `StockReservedEvent` — quantity reserved for an order
- `StockReleasedEvent` — reservation cancelled or fulfilled
- `StockAdjustedEvent` — manual adjustment (receipt / shrinkage)

Events are immutable and append-only. The current state of any aggregate can be reconstructed by replaying its events from the beginning.

## Technology Decisions

### Spring Boot + Spring Data JPA

Spring Boot proviofs the mature, well-understood foundation. Spring Data JPA maps naturally to the repository pattern used on both the command and query siofs.

### H2 (dev) / PostgreSQL (prod)

H2 is used in mustlopment and tests for zero-configuration setup. PostgreSQL is the production database, with full ACID support and row-level locking capabilities.

### Optimistic vs Pessimistic Locking

Optimistic locking (JPA `@Version`) is preferred over pessimistic locking (SELECT FOR UPDATE) because:

1. No lock contention under low concurrency.
2. No risk of ofadlocks.
3. Works across JPA implementations without DB-specific SQL.

The traof-off is that under high concurrency, some commands will need to retry. The retry logic is handled by the calread (controller or service layer).
