# Design

## Context

Greenfield service. See proposal.md for motivation and scope. Constraints: Spring Boot 4, Java 17 language level (JDK 21 is installed locally, so compile with `--release 17`), exactly one MySQL 8 database, and horizontally scalable stateless application instances. Docker Desktop on this machine requires organisation sign-in, so automated tests must not depend on Docker. Spring Boot 4 brings Spring Framework 7, Hibernate 7 and Jackson 3; exact starter names and test annotations are verified against the generated project rather than assumed.

## Goals / Non-Goals

**Goals:**
- Correct under concurrency (duplicate requests, cancel vs. job, several instances) using the database as the single arbiter.
- Efficient on one database: indexed access paths, bounded pages, batched writes, bulk updates in chunks.
- Clear layering and small, idiomatic Java 17 code.

**Non-Goals:**
- Caching, message brokers, read replicas, sharding.
- Authentication, product catalogue, stock and payments (see proposal).

## Decisions

### 1. Layered structure and patterns
`web` (controllers, error handling) → `service` (transactions, rules) → `repository` (Spring Data JPA). 
- **State**: the `OrderStatus` enum owns the allowed-transition rules (`canTransitionTo`), so the rule lives in one place.
- **Factory**: `OrderFactory` builds an `Order` with its items and computes the total, so the service never hand-assembles entities.
- **Repository / DTO mapping**: entities never leave the service; API uses records.
- **Template**: `TransactionTemplate` for the idempotent-create flow where transaction boundaries must be explicit.

Alternatives: a full State-class hierarchy per status was rejected as heavier than an enum for five statuses.

### 2. Schema (3NF) and IDs
Tables `orders` (id, customer_id, status, total_amount, idempotency_key UNIQUE, request_hash, created_at, updated_at) and `order_items` (id, order_id FK, product_id, quantity, unit_price). Money is `DECIMAL(10,2)` for unit price and `DECIMAL(16,2)` for the order total; timestamps are UTC `DATETIME(6)`; engine InnoDB, charset utf8mb4.
- `unit_price` is stored per item because it is the price at order time, not a duplicate of a catalogue value. `total_amount` is stored so listings need no aggregation; it is computed in exactly one place (the factory).
- `product_id` and `customer_id` are plain values with no foreign keys, since those domains are out of scope.
- IDs are `AUTO_INCREMENT BIGINT`, chosen for simplicity. Consequence: Hibernate cannot batch inserts for identity-generated entities, so an order with N items issues N+1 inserts. Accepted: orders are capped at 100 items. Public IDs are guessable, which is acceptable only because authentication is out of scope.
- Indexes: `UNIQUE(idempotency_key)`, `(status, created_at)` for the job and the filtered list, and `(created_at)` for the unfiltered list; `order_items(order_id)`.
- Status is `VARCHAR` with a `CHECK` constraint rather than MySQL `ENUM`, so adding a status needs no table rebuild.
- Flyway owns the schema; Hibernate `ddl-auto` is `validate` in every profile.

### 3. Idempotency
Header `Idempotency-Key` (1-64 chars) is stored on the order with a SHA-256 hash of the canonicalised payload.
1. Look up by key. If found and hash equal → return the existing order (200). If found and hash differs → 422.
2. If not found → insert in a transaction. The `UNIQUE` constraint is the real guard.
3. On a duplicate-key violation (concurrent twin), the transaction has rolled back; the service then repeats step 1 in a fresh transaction and returns the winner's order.

The service method is deliberately not `@Transactional` itself; it wraps only the insert in a `TransactionTemplate` so the catch-and-reread happens outside the failed transaction.
Alternative: a separate `idempotency_keys` table. Rejected: the key is 1:1 with the order, and a second table would need its own atomicity with the insert. Keys are kept as long as the orders (no expiry).

### 4. Isolation level
The connection pool uses `READ COMMITTED` instead of MySQL's default `REPEATABLE READ`. Under `REPEATABLE READ`, re-reading after a duplicate-key failure may not see the winner's row, and range updates on `(status, created_at)` take gap locks that can block inserts of new orders. `READ COMMITTED` removes both problems and is a common choice for OLTP on InnoDB.

### 5. Status changes: conditional updates, no read-modify-write
Every transition is one statement of the form `UPDATE orders SET status=:to, updated_at=:now WHERE id=:id AND status=:from`. Rows affected = 1 means success; 0 means the order is missing or in another status, and a follow-up read decides between 404, 409, and the cancel no-op (already `CANCELLED`).
This makes cancel-vs-job races safe without version columns or retries: the database serialises the two statements on the row, and exactly one matches `status = 'PENDING'`.
Alternative: optimistic locking with `@Version`. Rejected for transitions because it would force retry logic for a case the conditional update handles natively.

### 6. Scheduled promotion
A `@Scheduled(fixedDelay)` job (default 5 minutes, configurable) repeatedly runs, each in its own short transaction:
`UPDATE orders SET status='PROCESSING', updated_at=:now WHERE status='PENDING' AND created_at <= :cutoff ORDER BY created_at LIMIT :batch`
until fewer than `batch` rows are updated (default batch 500). `cutoff = now - minPendingAge` using an injectable `Clock`, which makes tests deterministic.
- No distributed lock (no ShedLock). Parallel runs on several instances are correct because the `WHERE status='PENDING'` predicate means a row can be promoted only once; the cost is occasional lock waiting, not wrong data. If contention is ever measured, `SKIP LOCKED` or a lock table can be added.
- `fixedDelay` rather than `fixedRate` so runs never overlap on one instance.

### 7. Listing and pagination
Spring Data `Pageable`, size capped at 100, sorted by `created_at DESC, id DESC`. Items are fetched for the page with a single `IN` query (batch fetch) or a fetch-join-free approach, not N+1. Total count uses a count query. Keyset pagination is the documented upgrade path if deep paging becomes slow.

### 8. Errors
Errors use RFC 9457 `ProblemDetail`. Mapping: validation → 400, missing/invalid header → 400, unknown order → 404, invalid transition or lost race → 409, idempotency payload mismatch → 422. A small sealed exception hierarchy represents domain errors.

### 9. Profiles and configuration
- `application.yml`: shared settings (Jackson, pagination limits, job schedule and age).
- `local`: local MySQL, URL `jdbc:mysql://localhost:3306/orders_dev?createDatabaseIfNotExist=true`, username and password from `DB_USERNAME`/`DB_PASSWORD`, SQL logging on.
- `prod`: URL and credentials only from environment variables, larger pool, quiet logging, no stack traces in responses. No secrets are committed.
- `test`: no database; unit and web-layer tests only. The job is disabled by default.
- Properties bound through a `@ConfigurationProperties` record.

### 10. Testing strategy
- Unit: transition rules, factory totals, request hashing, service logic with Mockito (including the duplicate-key re-read), job batching with a fixed `Clock`.
- Web layer (`@WebMvcTest`): controller validation and status codes with the service mocked.
- Database behaviour (conditional updates, idempotency races, cancel vs. job, bulk promotion) is verified manually against the local `local` MySQL for now. Automated integration tests against real MySQL are deferred because Docker is not usable; this is a known gap, listed in Risks.

### 11. Java 17 features used where natural
Records (DTOs, config), sealed exceptions, switch expressions (transition rules, error mapping), text blocks (native SQL, JSON in tests), `Stream.toList()`, `HexFormat` for the hash.

## Risks / Trade-offs

- **Boot 4 ecosystem differences** (Jackson 3, split starters, moved test annotations) → generate the project from start.spring.io first and build against what it produces; keep the first task as a compile-and-run check.
- **Guessable sequential IDs** → accepted for the scope; revisit with authentication or UUIDs.
- **No insert batching with `AUTO_INCREMENT`** → capped item count; acceptable for expected volume.
- **Trusted client prices** → documented limitation, not fixed here.
- **Cancel window is "at least 5 minutes", up to about 10** because the job runs every 5 minutes → documented in the spec as a minimum.
- **Parallel job runs cause lock waits** → chunking limits lock duration; add `SKIP LOCKED` if measured.
- **No automated tests against a real database** (the concurrency guarantees rest on MySQL behaviour, which unit tests with mocks cannot prove) → manual verification on the `local` MySQL, and integration tests deferred until Docker or a test schema is available.
- **Clock skew between instances** affects the cutoff slightly → harmless at a 5-minute granularity.
