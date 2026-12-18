package com.example.orders.exception;

public final class IdempotencyKeyReuseException extends OrderDomainException {

	public IdempotencyKeyReuseException(String key) {
		super("Idempotency key '%s' was already used with a different request payload".formatted(key));
	}

}
