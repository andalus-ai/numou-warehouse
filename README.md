# Numou Warehouse

Numou Warehouse is the reusable warehouse-management and physical-execution bounded context. It is extracted from the former `warehouse/` module in [numou-supply-chain](https://github.com/andalus-ai/numou-supply-chain).

## Ownership

Warehouse owns the operational execution of work inside a facility: warehouse work orders, execution attempts, task coordination, operational recovery, and warehouse-specific audit artifacts.

It does **not** own the authoritative stock ledger, stock balances, reservations, procurement commitments, customer orders, or transportation.

| Concern | Authority |
|---|---|
| Physical warehouse work and execution state | numou-warehouse |
| Stock movements, balances and reservations | numou-inventory |
| Purchase requisitions and purchase commitments | numou-procurement |
| Demand allocation and fulfillment lifecycle | numou-fulfillment |
| Transportation, carriers and delivery | numou-logistics |
| Cross-domain supply-chain visibility and orchestration | numou-supply-chain |

## Modules

- `warehouse-domain`: framework- and persistence-neutral warehouse work model.
- `warehouse-application`: execution use cases, ports, idempotency, recovery and audit orchestration.
- `warehouse-persistence-jdbc`: JDBC repositories, outbox persistence and PostgreSQL migrations.
- `warehouse-artifact-filesystem`: filesystem implementation of the recovery audit artifact-store port.
- `warehouse-integration-inventory`: concrete adapter implementing the Warehouse-owned inventory gateway port using the tenant-scoped Inventory application API.

## Architecture

The domain and application layers must remain independent of Quarkus, HTTP, database vendors and deployment topology. Inventory integration is expressed through application ports; Inventory remains the stock authority. Cross-context work uses explicit contracts, idempotent commands, durable events/outbox and reconciliation rather than shared database tables or distributed transactions.

The repository supports composition in a modular monolith and standalone deployment behind adapters. Independent repository ownership does not mandate a separate microservice.

## Build

This Maven reactor inherits `numou-framework` from the sibling `../core/framework` checkout and aligns with the Numou platform version. Build with:

```bash
mvn verify
```

PostgreSQL/Testcontainers integration tests require the configured database test runtime. Do not claim integration coverage has passed unless it has actually run.

## Guidance

Read [AGENTS.md](AGENTS.md) and [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) before changing module ownership or execution invariants.
