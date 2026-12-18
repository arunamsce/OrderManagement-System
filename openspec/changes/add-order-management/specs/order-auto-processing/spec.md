# Spec Delta

## Purpose

Automatically advances waiting orders to `PROCESSING` on a schedule, while leaving customers a guaranteed window to cancel.

## ADDED Requirements

### Requirement: Scheduled promotion of pending orders
The system SHALL run a job every 5 minutes that moves every `PENDING` order that has existed for at least the configured minimum pending age to `PROCESSING`. The default minimum pending age SHALL be 5 minutes.

#### Scenario: Old pending order
- **WHEN** the job runs and an order has been `PENDING` for 6 minutes
- **THEN** the order becomes `PROCESSING`

#### Scenario: Recent pending order
- **WHEN** the job runs and an order was created 1 minute ago
- **THEN** the order stays `PENDING`

#### Scenario: Orders in other statuses
- **WHEN** the job runs
- **THEN** orders that are `PROCESSING`, `SHIPPED`, `DELIVERED` or `CANCELLED` are not modified

### Requirement: Cancellation window
The system SHALL keep an order cancellable for at least the minimum pending age after its creation, so that the job never promotes an order younger than that age.

#### Scenario: Cancel just before the job runs
- **WHEN** a customer cancels an order 5 minutes after creating it, before the job has promoted it
- **THEN** the order becomes `CANCELLED` and is not promoted

### Requirement: Safe repeated and parallel runs
The system SHALL ensure that running the job twice, or on several application instances at once, changes each eligible order exactly once and never produces an invalid state.

#### Scenario: Two instances run together
- **WHEN** two instances run the job at the same moment over the same eligible orders
- **THEN** each eligible order ends as `PROCESSING` and no error is surfaced to clients

### Requirement: Large backlogs are handled in bounded batches
The system SHALL process a large backlog of eligible orders in bounded batches, so that no single database transaction holds locks on an unbounded number of rows.

#### Scenario: Large backlog
- **WHEN** 10000 orders are eligible at a run
- **THEN** all of them become `PROCESSING` by the end of the run, in multiple batches

### Requirement: Job configuration
The system SHALL allow the schedule, minimum pending age and batch size to be configured per environment, and SHALL allow the job to be disabled.

#### Scenario: Job disabled
- **WHEN** the job is disabled by configuration
- **THEN** no order is promoted automatically
