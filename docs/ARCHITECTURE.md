# Warehouse architecture and ownership

## Bounded context

Numou Warehouse owns physical warehouse execution: warehouse work orders and lines, execution attempts, command receipts, execution coordination, recovery, operational audit, and warehouse recovery artifact storage.

It does not own inventory truth, procurement, demand fulfillment, or transportation.

## Authoritative ownership

| Concern | Owner | Warehouse interaction |
|---|---|---|
| Stock movements, balances, availability and reservations | numou-inventory | Invoke versioned application ports/contracts; consume outcomes |
| Physical tasks, handling and execution attempts | numou-warehouse | Authoritative |
| Purchase requisitions, supplier selection and purchase orders | numou-procurement | Receive expected-receipt work through an explicit contract |
| Demand allocation and fulfillment lifecycle | numou-fulfillment | Receive picking/packing work; publish execution outcomes |
| Shipment, carrier and delivery lifecycle | numou-logistics | Handover dispatch-ready goods through a contract |
| Cross-domain visibility/orchestration | numou-supply-chain | Consume warehouse events; do not own warehouse state |

Warehouse execution may request an Inventory operation, but must not write Inventory tables or maintain an independent quantity ledger. A physical operation and its inventory consequence must be correlated with idempotency keys and durable outcomes. Recovery must reconcile ambiguous outcomes rather than blindly replay non-idempotent stock mutations.

## Existing module structure

- `warehouse-domain`: `WarehouseWorkOrder`, `WarehouseWorkLine`, `WarehouseWorkStatus`, `WarehouseWorkType`.
- `warehouse-application`: execution services, inventory gateway ports, execution attempts, recovery workers, outbox event model and recovery audit orchestration.
- `warehouse-persistence-jdbc`: JDBC repositories and Flyway migrations V1–V9.
- `warehouse-artifact-filesystem`: filesystem adapter for recovery audit artifacts.

## Hexagonal boundaries

- Domain contains warehouse invariants and must not import framework, JDBC, HTTP or Inventory persistence implementations.
- Application owns use cases and outbound ports. Inventory integration is a port, not a compile-time dependency on Inventory's implementation or database.
- Persistence and artifact storage implement application-owned ports.
- `warehouse-application` owns `InventoryWarehouseGateway` as an outbound port and has no dependency on Inventory implementation/domain artifacts.
- `warehouse-integration-inventory` is an integration adapter module; it implements the port using `TenantScopedInventoryService`. Keep this dependency outside the Warehouse domain/application core.
- Future REST, messaging, scanner, RFID, automation and device integrations belong in inbound/outbound adapters, not domain classes.
- Keep composition explicit so the same domain behavior can run in a modular monolith or behind a standalone service adapter.

## Recovery and audit

The extracted implementation includes durable execution attempts, lease/claim handling, retry policy, replay payloads, transactional outbox, operator audit, archive manifests, export jobs and filesystem artifact storage. These are existing capabilities, not a license to expand recovery into a generic platform workflow engine.

Preserve:
- tenant-scoped access and authorization at application and persistence boundaries;
- idempotent command acceptance and duplicate-safe execution;
- concurrency-safe claims/leases;
- atomic local persistence of execution state and outbox records;
- immutable/operator-attributable audit history;
- explicit recovery states, bounded retries and reconciliation;
- migration ordering and backward compatibility.

Do not move general workflow, generic audit, document storage, identity, authorization or stock-ledger responsibilities into Warehouse.

## Extraction notes

The original `warehouse/` reactor subtree was copied intact from `numou-supply-chain` and promoted to this repository root. The former parent relationship to `numou-supply` was replaced with the Numou framework parent. The module POMs and package names remain stable to minimize source churn.

The former source repository must retain no duplicate Warehouse implementation after its own follow-up cleanup. That source cleanup is intentionally separate from this extraction PR so the new repository can be reviewed and validated before deleting the source subtree.
