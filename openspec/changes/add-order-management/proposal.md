# Proposal

## Why

There is no backend for taking and tracking customer orders. We need a small, scalable order-processing service where customers can place multi-item orders, look them up, list them, cancel them while still cancellable, and have orders advance automatically through fulfilment.

## What Changes

- New Spring Boot 4 / Java 17 REST service backed by a single MySQL database.
- Create an order from a request payload containing the customer and its items; the server computes the total.
- Idempotent order creation, driven by a client-supplied `Idempotency-Key`.
- Retrieve an order by ID; list orders with optional status filter and pagination.
- Order statuses `PENDING`, `PROCESSING`, `SHIPPED`, `DELIVERED`, plus `CANCELLED`; forward-only status updates.
- Cancel an order only while it is `PENDING`.
- Background job (every 5 minutes) that moves `PENDING` orders to `PROCESSING` once they have waited a minimum age (default 5 minutes), preserving a real cancellation window.
- Spring profiles for `local`, `prod` and `test`.
- Automated JUnit 5 unit and web-layer tests (no Docker or database required); database behaviour is verified manually for now.

**Out of scope (non-goals):**
- Product catalogue, stock/inventory, and payment. Items are described entirely by the order payload.
- Authentication and authorisation. `customerId` is a plain field, so any caller can read or cancel any order.
- Price verification. `unitPrice` is trusted from the client; a real system would take it from a catalogue.
- Caching of orders (status changes too often to give a useful hit rate).
- Distributed scheduler locking and multi-database setups.

## Capabilities

### New Capabilities
- `order-placement`: Creating an order from a payload with validation, a server-computed total, and idempotent creation.
- `order-retrieval`: Fetching a single order by ID and listing orders with optional status filter and pagination.
- `order-status-management`: Forward-only status updates and customer cancellation of `PENDING` orders.
- `order-auto-processing`: Scheduled promotion of sufficiently old `PENDING` orders to `PROCESSING`.

### Modified Capabilities

None. There are no existing specs.

## Impact

- New code: a Maven project (Spring Boot 4, Java 17 target) with REST controllers, service layer, JPA/Hibernate persistence, Flyway migrations, and scheduling.
- New external dependency: MySQL 8 (local instance for `local`; environment-supplied for `prod`).
- New public HTTP API under `/api/v1/orders`.
- New database schema: `orders`, `order_items`.
