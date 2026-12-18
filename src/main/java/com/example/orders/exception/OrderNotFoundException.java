package com.example.orders.exception;

public final class OrderNotFoundException extends OrderDomainException {

	public OrderNotFoundException(Long id) {
		super("Order %d not found".formatted(id));
	}

}
