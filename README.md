# Order Management Service

Spring Boot 4 (Java 17) backend for placing and tracking orders, backed by a single MySQL database.

## Features

- Create an order with multiple items — idempotent via the `Idempotency-Key` header
- Get an order by ID; list orders (optional `status` filter, paginated, newest first)
- Forward-only status updates: `PENDING → PROCESSING → SHIPPED → DELIVERED`
- Cancel an order, only while `PENDING`
- Background job: every 5 minutes, `PENDING` orders older than 5 minutes become `PROCESSING`

## Profiles

| Profile | Purpose | Database |
|---|---|---|
| `local` (default) | Local development | `jdbc:mysql://localhost:3306/orders_dev` (created if missing) |
| `prod` | Production | `DB_URL` |
| `test` | Unit tests (job disabled) | none |

Environment variables:

| Variable | Used by | Notes |
|---|---|---|
| `DB_USERNAME` | local, prod | local default `root` |
| `DB_PASSWORD` | local, prod | local default `root@123` |
| `DB_URL` | prod | required, e.g. `jdbc:mysql://host:3306/orders` |

Job settings (`app.orders.processing.*`): `enabled`, `fixed-delay`, `min-pending-age`, `batch-size`.
Override via env, e.g. `APP_ORDERS_PROCESSING_MIN_PENDING_AGE=PT10S`.

The schema is managed by Flyway (`src/main/resources/db/migration`); Hibernate only validates it.

## Run

```bash
DB_USERNAME=root DB_PASSWORD='<password>' ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
# production
SPRING_PROFILES_ACTIVE=prod DB_URL=... DB_USERNAME=... DB_PASSWORD=... java -jar target/orders-*.jar
```

## Tests

```bash
./mvnw test
```

Unit tests only (JUnit 5, Mockito, `@WebMvcTest`). No Docker or database is required.

## Frontend

The order workspace is in `Winter Task FE`. With the backend running on port 8080:

```bash
cd "Winter Task FE"
npm install
npm run dev
```

Open the Vite URL (normally `http://localhost:5173`). The development server proxies `/api` requests to the backend. Create orders, look up IDs, filter and page through orders, update statuses, and cancel pending orders. The response panel shows API errors and idempotent replays; the concurrent request button sends five identical requests using the current key.

Cancellation is enforced by the backend while an order is `PENDING`, not by a strict five-minute deadline. The background job makes pending orders eligible for processing after five minutes, and may run later.

## API

Interactive docs (Swagger UI): <http://localhost:8080/swagger-ui.html> — raw OpenAPI spec at `/v3/api-docs`. Disabled in the `prod` profile.

Base path `/api/v1/orders`. Errors are RFC 9457 `application/problem+json`.

```bash
# Create (201; replaying the same key + payload returns 200 with Idempotent-Replayed: true)
curl -i -X POST localhost:8080/api/v1/orders \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: 6f1c-001' \
  -d '{"customerId":"C1","items":[{"productId":"P1","quantity":2,"unitPrice":10.50}]}'

curl localhost:8080/api/v1/orders/1
curl 'localhost:8080/api/v1/orders?status=PENDING&page=0&size=20'
curl -X PATCH localhost:8080/api/v1/orders/1/status -H 'Content-Type: application/json' -d '{"status":"SHIPPED"}'
curl -X POST localhost:8080/api/v1/orders/1/cancel
```

| Status | Meaning |
|---|---|
| 400 | Invalid body, header, parameter, or `CANCELLED` via PATCH |
| 404 | Order not found |
| 409 | Illegal status transition / cancel after processing started |
| 422 | Idempotency key reused with a different payload |

Health: `/actuator/health`.
