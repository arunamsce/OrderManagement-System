package com.example.orders.exception;

import com.example.orders.domain.OrderStatus;

public final class InvalidStatusTransitionException extends OrderDomainException {

	public InvalidStatusTransitionException(Long id, OrderStatus current, OrderStatus requested) {
		super("Order %d cannot move to %s from its current status %s".formatted(id, requested, current));
	}

	public InvalidStatusTransitionException(Long id, OrderStatus current) {
		super("Order %d cannot be cancelled because its status is %s".formatted(id, current));
	}

}
