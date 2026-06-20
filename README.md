# cqrs-inventory

A production-grade inventory management service demonstrating the **Command Query Responsibility Segregation (CQRS)** pattern with event sourcing, built with Spring Boot.

## Overview

`cqrs-inventory` separates read and write concerns into independent models and handlers, allowing each side to scale, evolve, and be optimized independently. The write model enforces business invariants and emits domain events; the read model projects those events into query-optimized views.

## Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                        API Layer                            │
│              InventoryController (REST)                     │
└────────────────┬───────────────────┬────────────────────────┘
                 │                   │
        Commands │                   │ Queries
                 ▼                   ▼
┌───────────────────┐     ┌─────────────────────┐
│   Command Bus     │     │     Query Bus        │
│                   │     │                      │
│ ReserveStock      │     │ GetInventory         │
│ AdjustStock       │     │ ListLowStock         │
│ CreateItem        │     │ GetReservations      │
└────────┬──────────┘     └──────────┬───────────┘
         │                           │
         ▼                           ▼
┌───────────────────┐     ┌─────────────────────┐
│   Write Model     │     │    Read Model        │
│  (Transactional)  │     │  (Query-optimized)   │
│                   │     │                      │
│  InventoryItem    │     │  InventoryView       │
│  Reservation      │     │  StockSummary        │
└────────┬──────────┘     └─────────────────────┘
         │
         ▼
┌───────────────────┐
│   Event Store     │
│  (Domain Events)  │
└───────────────────┘
```

## Features

- **CQRS pattern** with dedicated command and query handlers
- **Optimistic locking** for concurrent stock reservations
- **Event sourcing** for full audit trail of inventory changes
- **REST API** with structured error responses
- **JPA-based persistence** with H2 (dev) and PostgreSQL (prod) support

## Getting Started

### Prerequisites

- Java 17+
- Maven 3.8+

### Running locally

```bash
mvn spring-boot:run
```

The service starts on `http://localhost:8080`.

### Running tests

```bash
mvn test
```

## API Reference

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/api/inventory/{storeId}` | List inventory for a store |
| `GET` | `/api/inventory/{storeId}/item/{sku}` | Get item details |
| `POST` | `/api/inventory/{storeId}/reserve` | Reserve stock |
| `POST` | `/api/inventory/{storeId}/adjust` | Adjust stock quantity |

## Configuration

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/inventory
    username: ${DB_USER}
    password: ${DB_PASS}
```

## Project Structure

```
src/
├── main/java/com/example/inventory/
│   ├── api/           # REST controllers
│   ├── commands/      # Command objects (write side)
│   ├── handlers/      # Command & query handlers
│   ├── queries/       # Query objects (read side)
│   ├── model/         # Domain entities
│   ├── repository/    # Spring Data repositories
│   ├── events/        # Domain events
│   └── config/        # Spring configuration
└── test/java/com/example/inventory/
    └── InventoryTest.java
```

## License

MIT
