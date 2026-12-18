package com.example.orders.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;

import com.example.orders.domain.Order;
import com.example.orders.dto.CreateOrderRequest;
import com.example.orders.dto.OrderItemRequest;
import com.example.orders.exception.IdempotencyKeyReuseException;
import com.example.orders.repository.OrderRepository;

class OrderCreationServiceTest {

	private final OrderRepository repository = mock(OrderRepository.class);
	private final RequestHasher hasher = new RequestHasher();
	private final OrderFactory factory = new OrderFactory(
			Clock.fixed(Instant.parse("2026-12-18T10:00:00Z"), ZoneOffset.UTC));
	private final CreateOrderRequest request = new CreateOrderRequest("C1",
			List.of(new OrderItemRequest("P1", 2, new BigDecimal("10.50"))));

	private OrderCreationService service;

	@BeforeEach
	void setUp() {
		service = new OrderCreationService(repository, factory, hasher, mock(PlatformTransactionManager.class));
		when(repository.save(any(Order.class))).thenAnswer(call -> call.getArgument(0));
	}

	@Test
	void newKeyCreatesAndSavesOrder() {
		when(repository.findByIdempotencyKey("k1")).thenReturn(Optional.empty());

		OrderCreationResult result = service.create(request, "k1");

		assertThat(result.created()).isTrue();
		assertThat(result.order().customerId()).isEqualTo("C1");
		assertThat(result.order().totalAmount()).isEqualByComparingTo("21.00");
		verify(repository).save(any(Order.class));
	}

	@Test
	void sameKeyAndPayloadReturnsExistingOrderWithoutSaving() {
		Order existing = factory.create(request, "k1", hasher.hash(request));
		when(repository.findByIdempotencyKey("k1")).thenReturn(Optional.of(existing));

		OrderCreationResult result = service.create(request, "k1");

		assertThat(result.created()).isFalse();
		assertThat(result.order().totalAmount()).isEqualByComparingTo("21.00");
		verify(repository, never()).save(any(Order.class));
	}

	@Test
	void sameKeyWithDifferentPayloadIsRejectedWithoutSaving() {
		var other = new CreateOrderRequest("C1", List.of(new OrderItemRequest("P1", 3, new BigDecimal("10.50"))));
		Order existing = factory.create(other, "k1", hasher.hash(other));
		when(repository.findByIdempotencyKey("k1")).thenReturn(Optional.of(existing));

		assertThatThrownBy(() -> service.create(request, "k1")).isInstanceOf(IdempotencyKeyReuseException.class);
		verify(repository, never()).save(any(Order.class));
	}

	@Test
	void duplicateKeyOnInsertReturnsTheWinnersOrder() {
		Order winner = factory.create(request, "k1", hasher.hash(request));
		when(repository.findByIdempotencyKey("k1")).thenReturn(Optional.empty(), Optional.of(winner));
		when(repository.save(any(Order.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

		OrderCreationResult result = service.create(request, "k1");

		assertThat(result.created()).isFalse();
		assertThat(result.order().customerId()).isEqualTo("C1");
	}

	@Test
	void duplicateKeyOnInsertWithDifferentPayloadIsRejected() {
		var other = new CreateOrderRequest("C9", List.of(new OrderItemRequest("P9", 1, new BigDecimal("1.00"))));
		Order winner = factory.create(other, "k1", hasher.hash(other));
		when(repository.findByIdempotencyKey("k1")).thenReturn(Optional.empty(), Optional.of(winner));
		when(repository.save(any(Order.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

		assertThatThrownBy(() -> service.create(request, "k1")).isInstanceOf(IdempotencyKeyReuseException.class);
	}

	@Test
	void integrityFailureWithNoExistingOrderIsPropagated() {
		when(repository.findByIdempotencyKey("k1")).thenReturn(Optional.empty());
		when(repository.save(any(Order.class))).thenThrow(new DataIntegrityViolationException("check constraint"));

		assertThatThrownBy(() -> service.create(request, "k1")).isInstanceOf(DataIntegrityViolationException.class);
	}

}
