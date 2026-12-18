# Spec Delta

## Purpose

Lets a customer place an order containing multiple items from a single request payload, safely retryable without creating duplicate orders.

## ADDED Requirements

### Requirement: Create order from payload
The system SHALL create an order from a request containing a customer ID and one or more items, each with a product ID, quantity and unit price. The new order SHALL have status `PENDING` and a server-generated order ID.

#### Scenario: Successful creation
- **WHEN** a client submits a valid order with two items and a new idempotency key
- **THEN** the system responds with HTTP 201 and the created order, including its ID, status `PENDING`, items and total

#### Scenario: Total is computed by the server
- **WHEN** a client submits items with quantity 2 at price 10.50 and quantity 1 at price 4.00
- **THEN** the order total is 25.00 regardless of any total supplied by the client

### Requirement: Order payload validation
The system SHALL reject an order request that has no customer ID, no items, more than 100 items, a quantity outside 1 to 1000, or a unit price that is negative, above 99999999.99, or has more than two decimals. Rejections SHALL return HTTP 400 identifying the invalid fields, and SHALL NOT create an order.

#### Scenario: Empty item list
- **WHEN** a client submits an order with no items
- **THEN** the system responds with HTTP 400 and creates no order

#### Scenario: Invalid quantity
- **WHEN** a client submits an item with quantity 0
- **THEN** the system responds with HTTP 400 naming the offending field

### Requirement: Idempotent creation
The system SHALL require an `Idempotency-Key` header on order creation. Repeating a request with the same key and an identical payload SHALL return the originally created order and SHALL NOT create another.

#### Scenario: Retry with same key and payload
- **WHEN** a client repeats a successful creation request with the same key and payload
- **THEN** the system responds with HTTP 200 and the original order, and the number of stored orders is unchanged

#### Scenario: Concurrent duplicate requests
- **WHEN** two requests with the same key and payload arrive at the same time
- **THEN** exactly one order is created and both responses contain that same order

#### Scenario: Missing key
- **WHEN** a client submits an order without an `Idempotency-Key` header
- **THEN** the system responds with HTTP 400 and creates no order

### Requirement: Idempotency key reuse with different payload
The system SHALL reject a request that reuses an existing idempotency key with a different payload, returning HTTP 422 and leaving the original order unchanged.

#### Scenario: Key reused for a different order
- **WHEN** a client sends a different payload with a key that was already used
- **THEN** the system responds with HTTP 422 and the original order is not modified

### Requirement: Atomic creation
The system SHALL persist an order and all of its items atomically; a failure SHALL leave no partial order.

#### Scenario: Failure while saving items
- **WHEN** saving any item of a new order fails
- **THEN** no order and no items from that request are stored
