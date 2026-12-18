# Tasks

## 1. Project setup

- [x] 1.1 Generate a Maven project (Spring Boot 4, Java 17, group `com.example`, artifact `orders`) with web, validation, data-jpa, flyway (+ MySQL support), MySQL driver and actuator; verify `./mvnw -q compile` succeeds with `--release 17`
- [x] 1.2 Add `application.yml` plus `application-local.yml`, `application-prod.yml`, `application-test.yml` (datasource, READ COMMITTED pool setting, `ddl-auto=validate`, job and pagination properties as a `@ConfigurationProperties` record); verify the app starts under the `local` profile against the local MySQL and `/actuator/health` reports UP
- [x] 1.3 Add a `Clock` bean and a package skeleton (`web`, `service`, `repository`, `domain`, `dto`, `exception`, `scheduler`, `config`); verify the app still starts
- [x] 1.4 Set up the JUnit 5 test foundation with `spring-boot-starter-test` (JUnit Jupiter, AssertJ, Mockito) and the `spring-boot-starter-webmvc-test` slice support, with no Docker or database needed; verify a trivial JUnit test runs via `./mvnw test`

## 2. Schema and domain

- [x] 2.1 Write Flyway `V1__init_schema.sql` for `orders` and `order_items` with the unique key, status CHECK and indexes from design.md; verify the migration applies to an empty MySQL (done on the `local` profile: schema `orders_dev` migrated to v1)
- [x] 2.2 Implement `OrderStatus` with transition rules, `Order` and `OrderItem` entities, and `OrderFactory`; verify with JUnit 5 unit tests `OrderStatusTest` (parameterized `@ParameterizedTest` over every from/to status pair: only the three forward steps are allowed, `CANCELLED` and `DELIVERED` are terminal) and `OrderFactoryTest` (total computed from quantity x price, decimal rounding, items linked to the order)
- [x] 2.3 Implement `OrderRepository` including the conditional transition update and the chunked promotion update; verify it compiles, Hibernate `validate` accepts the entities against the migrated `local` schema on startup, and the queries are exercised in the manual pass (7.3)

## 3. Order placement

- [x] 3.1 Implement request records with validation rules and response records plus mapping; verify with `CreateOrderRequestValidationTest` (JUnit 5 + Jakarta `Validator`, no Spring context): empty items, more than 100 items, quantity 0 and 1001, negative price, more than two decimals, and missing customer
- [x] 3.2 Implement request hashing and idempotent `createOrder` (lookup, insert in `TransactionTemplate`, duplicate-key re-read); verify with `RequestHasherTest` (same payload gives same hash, any field change gives a different hash) and `OrderCreationServiceTest` (Mockito unit tests: new order, replay returns the existing order without saving, mismatch rejection, and a duplicate-key violation on insert re-reads and returns the winner's order)
- [x] 3.3 Implement `POST /api/v1/orders` with the `Idempotency-Key` header (201 new, 200 replay); verify with `OrderControllerCreateTest` (`@WebMvcTest` and `MockMvc` with the service mocked): 201, 200 on replay, 400 on missing header and invalid body, and 422 on key reuse

## 4. Retrieval

- [x] 4.1 Implement `GET /api/v1/orders/{id}` and the 404 mapping; verify with `OrderControllerQueryTest` (`@WebMvcTest`: 200 body shape, 404) and `OrderQueryServiceTest` (Mockito: found and not found)
- [x] 4.2 Implement `GET /api/v1/orders` with optional `status`, pagination, size cap and newest-first ordering, avoiding N+1 item loading; verify with `OrderControllerQueryTest` (`@WebMvcTest`: invalid status 400, size 500 gives 400, defaults 0/20, status filter passed to the service)

## 5. Status management

- [x] 5.1 Implement `PATCH /api/v1/orders/{id}/status` using conditional updates, including 400 for `CANCELLED`, 404 and 409 mapping; verify with `OrderStatusServiceTest` (Mockito unit tests: valid step, skipped step 409, backwards 409, terminal status 409, `CANCELLED` target 400, unknown order 404) and `OrderControllerStatusTest` (`@WebMvcTest` status codes)
- [x] 5.2 Implement `POST /api/v1/orders/{id}/cancel` with the already-cancelled no-op; verify with `OrderStatusServiceTest` (Mockito: pending gives `CANCELLED`, `PROCESSING`/`SHIPPED`/`DELIVERED` give 409, repeated cancel gives 200, unknown order 404) and `OrderControllerStatusTest` status-code tests
- [x] 5.3 Implement the `ProblemDetail` error handler with the sealed domain exceptions; verify with `GlobalExceptionHandlerTest` (`@WebMvcTest`: each exception maps to its status code with `application/problem+json` and the expected fields)

## 6. Auto-processing

- [x] 6.1 Implement the scheduled promotion job (fixedDelay, cutoff from `Clock`, batch loop, enable flag); verify with `PendingOrderProcessingJobTest` (Mockito unit tests with a fixed `Clock`: cutoff equals now minus the minimum age, the loop repeats while batches are full and stops on a short batch, and an empty backlog runs once) and a check that the job bean is absent when `enabled=false`

## 7. Documentation and final checks

- [x] 7.1 Write a README covering profiles, required environment variables, how to run with the local MySQL, the API with example requests, and how to run the unit tests; verify the documented commands work as written
- [x] 7.2 Run the full JUnit suite with `./mvnw test` and confirm every spec scenario that is checkable without a database maps to at least one test; verify all tests pass
- [x] 7.3 Manual end-to-end pass on the `local` profile against the local MySQL, since database behaviour is not covered by automated tests: create, replay with the same key (200), mismatched payload (422), concurrent duplicate creates with parallel `curl` (one order), get, list with filter and paging, status steps, cancel pending, cancel after processing (409), and the job promoting only orders older than the minimum age (lower `min-pending-age` and `fixed-delay` via environment for the check); verify behaviour matches the specs

## Deferred

- Integration tests against a real MySQL (Testcontainers, `*IT`), including concurrency tests for duplicate creates and cancel-versus-job races, are deferred until Docker Desktop is signed in or a test schema is agreed.
