# Agent guidance

This repository owns reusable warehouse-management and physical-execution capabilities. Preserve the bounded-context boundaries documented in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Required practices

- Read the architecture document and relevant module code/tests before changing behavior.
- Keep domain code framework- and persistence-neutral; put I/O behind application ports and adapters.
- Inventory owns stock movements, balances and reservations. Never create a competing warehouse stock ledger.
- Preserve tenant isolation, authorization, idempotency, concurrency safety, durable outbox/audit behavior and explicit recovery semantics.
- Add regression tests for changed invariants; use PostgreSQL integration tests for database-specific behavior.
- Avoid unrelated refactors and duplicated Numou foundation primitives.
- Do not claim tests passed unless executed; report unavailable dependencies and unexecuted integration tests.
- Use feature branches and pull requests; do not push implementation commits directly to `main`.

Keep this file as a concise policy index. Put detailed design in `docs/`.
