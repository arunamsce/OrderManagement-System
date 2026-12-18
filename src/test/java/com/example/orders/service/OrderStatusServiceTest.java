package com.example.orders.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.example.orders.domain.OrderStatus;
import com.example.orders.exception.InvalidRequestException;
import com.example.orders.exception.InvalidStatusTransitionException;
import com.example.orders.exception.OrderNotFoundException;
import com.example.orders.repository.OrderRepository;

class OrderStatusServiceTest {

	private static final Instant NOW = Instant.parse("2026-12-18T10:00:00Z");
	private static final long ID = 5L;

	private final OrderRepository repository = mock(OrderRepository.class);
	private final OrderStatusService service = new OrderStatusService(repository,
			Clock.fixed(NOW, ZoneOffset.UTC));

	@Test
	void validStepUpdatesStatusAndReturnsReloadedOrder() {
		when(repository.transition(ID, OrderStatus.PROCESSING, OrderStatus.SHIPPED, NOW)).thenReturn(1);
		when(repository.findById(ID)).thenReturn(Optional.of(OrderQueryServiceTest.order(ID, OrderStatus.SHIPPED)));

		var response = service.updateStatus(ID, OrderStatus.SHIPPED);

		assertThat(response.status()).isEqualTo(OrderStatus.SHIPPED);
	}

	@Test
	void skippedStepIsRejectedAsConflict() {
		when(repository.transition(ID, OrderStatus.PROCESSING, OrderStatus.SHIPPED, NOW)).thenReturn(0);
		when(repository.findById(ID)).thenReturn(Optional.of(OrderQueryServiceTest.order(ID, OrderStatus.PENDING)));

		assertThatThrownBy(() -> service.updateStatus(ID, OrderStatus.SHIPPED))
				.isInstanceOf(InvalidStatusTransitionException.class);
	}

	@Test
	void movingBackToPendingIsRejectedWithoutAnyUpdate() {
		when(repository.findById(ID)).thenReturn(Optional.of(OrderQueryServiceTest.order(ID, OrderStatus.PROCESSING)));

		assertThatThrownBy(() -> service.updateStatus(ID, OrderStatus.PENDING))
				.isInstanceOf(InvalidStatusTransitionException.class);
		verify(repository, never()).transition(anyLong(), any(), any(), any());
	}

	@Test
	void backwardsMoveIsRejected() {
		when(repository.transition(ID, OrderStatus.PENDING, OrderStatus.PROCESSING, NOW)).thenReturn(0);
		when(repository.findById(ID)).thenReturn(Optional.of(OrderQueryServiceTest.order(ID, OrderStatus.SHIPPED)));

		assertThatThrownBy(() -> service.updateStatus(ID, OrderStatus.PROCESSING))
				.isInstanceOf(InvalidStatusTransitionException.class);
	}

	@Test
	void cancelledOrderCannotBeMoved() {
		when(repository.transition(ID, OrderStatus.PENDING, OrderStatus.PROCESSING, NOW)).thenReturn(0);
		when(repository.findById(ID)).thenReturn(Optional.of(OrderQueryServiceTest.order(ID, OrderStatus.CANCELLED)));

		assertThatThrownBy(() -> service.updateStatus(ID, OrderStatus.PROCESSING))
				.isInstanceOf(InvalidStatusTransitionException.class);
	}

	@Test
	void cancelThroughStatusUpdateIsABadRequest() {
		assertThatThrownBy(() -> service.updateStatus(ID, OrderStatus.CANCELLED))
				.isInstanceOf(InvalidRequestException.class);
		verify(repository, never()).transition(anyLong(), any(), any(), any());
	}

	@Test
	void updateOfUnknownOrderIsNotFound() {
		when(repository.transition(eq(ID), any(), any(), any())).thenReturn(0);
		when(repository.findById(ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.updateStatus(ID, OrderStatus.SHIPPED))
				.isInstanceOf(OrderNotFoundException.class);
	}

	@Test
	void cancelPendingOrderSucceeds() {
		when(repository.transition(ID, OrderStatus.PENDING, OrderStatus.CANCELLED, NOW)).thenReturn(1);
		when(repository.findById(ID)).thenReturn(Optional.of(OrderQueryServiceTest.order(ID, OrderStatus.CANCELLED)));

		assertThat(service.cancel(ID).status()).isEqualTo(OrderStatus.CANCELLED);
	}

	@ParameterizedTest
	@EnumSource(value = OrderStatus.class, names = { "PROCESSING", "SHIPPED", "DELIVERED" })
	void cancelAfterProcessingStartedIsConflict(OrderStatus current) {
		when(repository.transition(ID, OrderStatus.PENDING, OrderStatus.CANCELLED, NOW)).thenReturn(0);
		when(repository.findById(ID)).thenReturn(Optional.of(OrderQueryServiceTest.order(ID, current)));

		assertThatThrownBy(() -> service.cancel(ID)).isInstanceOf(InvalidStatusTransitionException.class);
	}

	@Test
	void cancellingAnAlreadyCancelledOrderIsASuccessfulNoOp() {
		when(repository.transition(ID, OrderStatus.PENDING, OrderStatus.CANCELLED, NOW)).thenReturn(0);
		when(repository.findById(ID)).thenReturn(Optional.of(OrderQueryServiceTest.order(ID, OrderStatus.CANCELLED)));

		assertThat(service.cancel(ID).status()).isEqualTo(OrderStatus.CANCELLED);
	}

	@Test
	void cancelOfUnknownOrderIsNotFound() {
		when(repository.transition(ID, OrderStatus.PENDING, OrderStatus.CANCELLED, NOW)).thenReturn(0);
		when(repository.findById(ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.cancel(ID)).isInstanceOf(OrderNotFoundException.class);
	}

}
