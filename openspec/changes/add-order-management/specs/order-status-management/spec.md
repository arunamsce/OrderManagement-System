# Spec Delta

## Purpose

Defines the order lifecycle: which status changes are allowed, and how a customer can cancel an order that has not yet started processing.

## ADDED Requirements

### Requirement: Order statuses
The system SHALL support the statuses `PENDING`, `PROCESSING`, `SHIPPED`, `DELIVERED` and `CANCELLED`. Every order SHALL have exactly one status at any time.

#### Scenario: New order status
- **WHEN** an order is created
- **THEN** its status is `PENDING`

### Requirement: Forward-only status updates
The system SHALL allow a status update only to the next status in the sequence `PENDING`, `PROCESSING`, `SHIPPED`, `DELIVERED`. Any other change, including skipping a step, moving backwards, or changing a `CANCELLED` or `DELIVERED` order, SHALL be rejected with HTTP 409 and leave the order unchanged.

#### Scenario: Valid transition
- **WHEN** a client updates a `PROCESSING` order to `SHIPPED`
- **THEN** the system responds with HTTP 200 and the order is `SHIPPED`

#### Scenario: Skipped step
- **WHEN** a client updates a `PENDING` order to `SHIPPED`
- **THEN** the system responds with HTTP 409 and the order stays `PENDING`

#### Scenario: Cancelled order
- **WHEN** a client updates a `CANCELLED` order to any status
- **THEN** the system responds with HTTP 409

#### Scenario: Cancelling through the status update
- **WHEN** a client sets the status to `CANCELLED` through the status update operation
- **THEN** the system responds with HTTP 400 and the order is unchanged, because cancellation uses its own operation

### Requirement: Cancel pending order
The system SHALL allow cancelling an order only while it is `PENDING`, moving it to `CANCELLED`.

#### Scenario: Cancel pending order
- **WHEN** a client cancels a `PENDING` order
- **THEN** the system responds with HTTP 200 and the order status is `CANCELLED`

#### Scenario: Cancel after processing started
- **WHEN** a client cancels an order that is `PROCESSING`, `SHIPPED` or `DELIVERED`
- **THEN** the system responds with HTTP 409 and the order is unchanged

### Requirement: Repeated cancellation is safe
The system SHALL treat cancelling an already `CANCELLED` order as a successful no-op.

#### Scenario: Cancel twice
- **WHEN** a client cancels an order that is already `CANCELLED`
- **THEN** the system responds with HTTP 200 and the order remains `CANCELLED`

### Requirement: Concurrent changes cannot corrupt state
The system SHALL guarantee that of two competing changes to the same order, such as cancel and automatic processing, exactly one succeeds and the order never ends in a state that violates the allowed transitions.

#### Scenario: Cancel races with processing
- **WHEN** a cancel request and the automatic processing job act on the same `PENDING` order at the same time
- **THEN** the order ends as `CANCELLED` or `PROCESSING`, and a cancel that lost the race receives HTTP 409

### Requirement: Unknown order on change
The system SHALL respond with HTTP 404 when a status update or cancellation targets an order that does not exist.

#### Scenario: Cancel unknown order
- **WHEN** a client cancels an order ID that does not exist
- **THEN** the system responds with HTTP 404
