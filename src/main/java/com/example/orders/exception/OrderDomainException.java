package com.example.orders.exception;

public abstract sealed class OrderDomainException extends RuntimeException
		permits OrderNotFoundException, InvalidStatusTransitionException, IdempotencyKeyReuseException,
		InvalidRequestException {

	protected OrderDomainException(String message) {
		super(message);
	}

}
