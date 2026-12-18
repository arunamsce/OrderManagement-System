# Spec Delta

## Purpose

Lets clients read a single order by ID and browse orders, optionally narrowed by status, in bounded pages.

## ADDED Requirements

### Requirement: Retrieve order by ID
The system SHALL return the full order, including its items, when requested by order ID.

#### Scenario: Existing order
- **WHEN** a client requests an existing order by ID
- **THEN** the system responds with HTTP 200 containing the ID, customer ID, status, items, total and creation and update timestamps

#### Scenario: Unknown order
- **WHEN** a client requests an order ID that does not exist
- **THEN** the system responds with HTTP 404

### Requirement: List orders with optional status filter
The system SHALL list orders, newest first, and SHALL restrict the result to a single status when a status filter is supplied.

#### Scenario: No filter
- **WHEN** a client lists orders without a status filter
- **THEN** the response contains orders of every status, newest first

#### Scenario: Status filter
- **WHEN** a client lists orders with status `SHIPPED`
- **THEN** the response contains only `SHIPPED` orders

#### Scenario: Invalid status value
- **WHEN** a client supplies a status that is not a known status
- **THEN** the system responds with HTTP 400

### Requirement: Paginated listing
The system SHALL return list results in pages with a default size of 20 and a maximum size of 100, and SHALL include the total number of matching orders.

#### Scenario: Page size above the maximum
- **WHEN** a client requests a page size of 500
- **THEN** the system responds with HTTP 400 and returns no orders

#### Scenario: Second page
- **WHEN** a client requests page 1 with size 20 and 45 orders match
- **THEN** the response contains orders 21 to 40 and reports a total of 45
