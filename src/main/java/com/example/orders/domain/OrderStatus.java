package com.example.orders.domain;

import java.util.Optional;

public enum OrderStatus {

	PENDING, PROCESSING, SHIPPED, DELIVERED, CANCELLED;

	/** The only status an order may move to through a normal status update. */
	public Optional<OrderStatus> next() {
		return switch (this) {
			case PENDING -> Optional.of(PROCESSING);
			case PROCESSING -> Optional.of(SHIPPED);
			case SHIPPED -> Optional.of(DELIVERED);
			case DELIVERED, CANCELLED -> Optional.empty();
		};
	}

	public boolean canTransitionTo(OrderStatus target) {
		return next().filter(next -> next == target).isPresent();
	}

	/** The only status from which an order may move into this one through a normal status update. */
	public Optional<OrderStatus> predecessor() {
		return switch (this) {
			case PROCESSING -> Optional.of(PENDING);
			case SHIPPED -> Optional.of(PROCESSING);
			case DELIVERED -> Optional.of(SHIPPED);
			case PENDING, CANCELLED -> Optional.empty();
		};
	}

	public boolean isCancellable() {
		return this == PENDING;
	}

}
