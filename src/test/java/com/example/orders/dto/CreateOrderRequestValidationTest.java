package com.example.orders.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class CreateOrderRequestValidationTest {

	private static ValidatorFactory factory;
	private static Validator validator;

	@BeforeAll
	static void setUp() {
		factory = Validation.buildDefaultValidatorFactory();
		validator = factory.getValidator();
	}

	@AfterAll
	static void tearDown() {
		factory.close();
	}

	@Test
	void validRequestHasNoViolations() {
		assertThat(violations(order("C1", item("P1", 2, "10.50")))).isEmpty();
	}

	@Test
	void emptyItemListIsRejected() {
		assertThat(paths(violations(new CreateOrderRequest("C1", List.of())))).containsExactly("items");
	}

	@Test
	void nullItemListIsRejected() {
		assertThat(paths(violations(new CreateOrderRequest("C1", null)))).containsExactly("items");
	}

	@Test
	void moreThanOneHundredItemsAreRejected() {
		var items = Collections.nCopies(101, item("P1", 1, "1.00"));
		assertThat(paths(violations(new CreateOrderRequest("C1", items)))).containsExactly("items");
	}

	@Test
	void exactlyOneHundredItemsAreAccepted() {
		var items = IntStream.range(0, 100).mapToObj(i -> item("P" + i, 1, "1.00")).toList();
		assertThat(violations(new CreateOrderRequest("C1", items))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(ints = { 0, -1, 1001 })
	void quantityOutsideOneToOneThousandIsRejected(int quantity) {
		assertThat(paths(violations(order("C1", item("P1", quantity, "1.00"))))).containsExactly("items[0].quantity");
	}

	@ParameterizedTest
	@ValueSource(ints = { 1, 1000 })
	void quantityBoundsAreAccepted(int quantity) {
		assertThat(violations(order("C1", item("P1", quantity, "1.00")))).isEmpty();
	}

	@Test
	void negativePriceIsRejected() {
		assertThat(paths(violations(order("C1", item("P1", 1, "-0.01"))))).containsExactly("items[0].unitPrice");
	}

	@Test
	void moreThanTwoDecimalsAreRejected() {
		assertThat(paths(violations(order("C1", item("P1", 1, "1.001"))))).containsExactly("items[0].unitPrice");
	}

	@Test
	void priceAboveTheMaximumIsRejected() {
		assertThat(paths(violations(order("C1", item("P1", 1, "100000000.00"))))).containsExactly("items[0].unitPrice");
	}

	@Test
	void missingPriceIsRejected() {
		var item = new OrderItemRequest("P1", 1, null);
		assertThat(paths(violations(order("C1", item)))).containsExactly("items[0].unitPrice");
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "   " })
	void blankCustomerIsRejected(String customerId) {
		assertThat(paths(violations(order(customerId, item("P1", 1, "1.00"))))).containsExactly("customerId");
	}

	@Test
	void missingCustomerIsRejected() {
		assertThat(paths(violations(order(null, item("P1", 1, "1.00"))))).containsExactly("customerId");
	}

	@Test
	void blankProductIsRejected() {
		assertThat(paths(violations(order("C1", item(" ", 1, "1.00"))))).containsExactly("items[0].productId");
	}

	@Test
	void overlongCustomerIdIsRejected() {
		assertThat(paths(violations(order("x".repeat(65), item("P1", 1, "1.00"))))).containsExactly("customerId");
	}

	private Set<ConstraintViolation<CreateOrderRequest>> violations(CreateOrderRequest request) {
		return validator.validate(request);
	}

	private static Set<String> paths(Set<ConstraintViolation<CreateOrderRequest>> violations) {
		return violations.stream().map(v -> v.getPropertyPath().toString())
				.collect(java.util.stream.Collectors.toSet());
	}

	private static CreateOrderRequest order(String customerId, OrderItemRequest... items) {
		return new CreateOrderRequest(customerId, List.of(items));
	}

	private static OrderItemRequest item(String productId, int quantity, String price) {
		return new OrderItemRequest(productId, quantity, new BigDecimal(price));
	}

}
