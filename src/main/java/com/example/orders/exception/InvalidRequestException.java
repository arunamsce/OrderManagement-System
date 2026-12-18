package com.example.orders.exception;

public final class InvalidRequestException extends OrderDomainException {

	public InvalidRequestException(String message) {
		super(message);
	}

}
