package com.example.orders.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.example.orders.exception.IdempotencyKeyReuseException;
import com.example.orders.exception.InvalidStatusTransitionException;
import com.example.orders.exception.OrderDomainException;
import com.example.orders.exception.OrderNotFoundException;

/**
 * Maps domain errors to RFC 9457 problem responses. Framework errors (invalid body, missing header) are handled by
 * the base class, which already produces 400 problem responses.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	@ExceptionHandler(OrderDomainException.class)
	ProblemDetail handleDomain(OrderDomainException ex) {
		return ProblemDetail.forStatusAndDetail(statusOf(ex), ex.getMessage());
	}

	// The exception hierarchy is sealed, so the compiler-visible set of cases is closed; the final branch covers
	// InvalidRequestException.
	private static HttpStatus statusOf(OrderDomainException ex) {
		if (ex instanceof OrderNotFoundException) {
			return HttpStatus.NOT_FOUND;
		}
		if (ex instanceof InvalidStatusTransitionException) {
			return HttpStatus.CONFLICT;
		}
		if (ex instanceof IdempotencyKeyReuseException) {
			return HttpStatus.UNPROCESSABLE_ENTITY;
		}
		return HttpStatus.BAD_REQUEST;
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
				"Invalid value for parameter '%s'".formatted(ex.getName()));
	}

}
