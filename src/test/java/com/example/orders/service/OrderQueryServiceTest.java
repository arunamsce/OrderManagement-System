package com.example.orders.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.orders.domain.Order;
import com.example.orders.domain.OrderItem;
import com.example.orders.domain.OrderStatus;
import com.example.orders.exception.OrderNotFoundException;
import com.example.orders.repository.OrderRepository;

class OrderQueryServiceTest {

	private final OrderRepository repository = mock(OrderRepository.class);
	private final OrderQueryService service = new OrderQueryService(repository);

	@Test
	void getReturnsOrderWithItems() {
		when(repository.findById(7L)).thenReturn(Optional.of(order(7L, OrderStatus.PENDING)));

		var response = service.get(7L);

		assertThat(response.id()).isEqualTo(7L);
		assertThat(response.status()).isEqualTo(OrderStatus.PENDING);
		assertThat(response.items()).hasSize(1);
		assertThat(response.items().get(0).lineTotal()).isEqualByComparingTo("20.00");
	}

	@Test
	void getUnknownOrderThrowsNotFound() {
		when(repository.findById(99L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.get(99L)).isInstanceOf(OrderNotFoundException.class);
	}

	@Test
	void listWithoutStatusReadsAllOrdersNewestFirst() {
		when(repository.findAll(any(Pageable.class))).thenReturn(page(List.of(order(2L, OrderStatus.SHIPPED)), 45));

		var response = service.list(null, 1, 20);

		ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
		verify(repository).findAll(pageable.capture());
		assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
		assertThat(pageable.getValue().getPageSize()).isEqualTo(20);
		assertThat(pageable.getValue().getSort().toString()).isEqualTo("createdAt: DESC,id: DESC");
		assertThat(response.totalElements()).isEqualTo(45);
		assertThat(response.totalPages()).isEqualTo(3);
		assertThat(response.content()).hasSize(1);
	}

	@Test
	void listWithStatusFiltersByThatStatus() {
		when(repository.findByStatus(eq(OrderStatus.SHIPPED), any(Pageable.class)))
				.thenReturn(page(List.of(order(3L, OrderStatus.SHIPPED)), 1));

		var response = service.list(OrderStatus.SHIPPED, 0, 20);

		assertThat(response.content()).extracting(o -> o.status()).containsOnly(OrderStatus.SHIPPED);
	}

	static Order order(Long id, OrderStatus status) {
		Order order = new Order("C1", "key-" + id, "hash", new BigDecimal("20.00"), Instant.parse("2026-12-18T10:00:00Z"));
		order.addItem(new OrderItem("P1", 2, new BigDecimal("10.00")));
		ReflectionTestUtils.setField(order, "id", id);
		ReflectionTestUtils.setField(order, "status", status);
		return order;
	}

	private static Page<Order> page(List<Order> content, long total) {
		return new PageImpl<>(content, PageRequest.of(1, 20), total);
	}

}
