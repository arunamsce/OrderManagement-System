package com.example.orders.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.orders.domain.Order;
import com.example.orders.domain.OrderItem;
import com.example.orders.domain.OrderStatus;
import com.example.orders.dto.CreateOrderRequest;
import com.example.orders.dto.OrderItemRequest;

class OrderFactoryTest {

	private static final Instant NOW = Instant.parse("2026-12-18T10:00:00Z");

	private final OrderFactory factory = new OrderFactory(Clock.fixed(NOW, ZoneOffset.UTC));

	@Test
	void buildsPendingOrderWithClockTimestamps() {
		Order order = factory.create(request(item("P1", 1, "1.00")), "key-1", "hash-1");

		assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
		assertThat(order.getCustomerId()).isEqualTo("C1");
		assertThat(order.getIdempotencyKey()).isEqualTo("key-1");
		assertThat(order.getRequestHash()).isEqualTo("hash-1");
		assertThat(order.getCreatedAt()).isEqualTo(NOW);
		assertThat(order.getUpdatedAt()).isEqualTo(NOW);
	}

	@Test
	void totalIsSumOfQuantityTimesPrice() {
		Order order = factory.create(request(item("P1", 2, "10.50"), item("P2", 1, "4.00")), "k", "h");

		assertThat(order.getTotalAmount()).isEqualByComparingTo("25.00");
	}

	@Test
	void pricesAreNormalisedToTwoDecimals() {
		Order order = factory.create(request(item("P1", 3, "10.5"), item("P2", 1, "2")), "k", "h");

		assertThat(order.getItems()).extracting(OrderItem::getUnitPrice)
				.containsExactly(new BigDecimal("10.50"), new BigDecimal("2.00"));
		assertThat(order.getTotalAmount()).isEqualTo(new BigDecimal("33.50"));
	}

	@Test
	void everyItemIsLinkedToTheOrder() {
		Order order = factory.create(request(item("P1", 1, "1.00"), item("P2", 2, "2.00")), "k", "h");

		assertThat(order.getItems()).hasSize(2).allSatisfy(item -> assertThat(item.getOrder()).isSameAs(order));
		assertThat(order.getItems()).extracting(OrderItem::getProductId).containsExactly("P1", "P2");
	}

	@Test
	void freeItemsAreAllowed() {
		Order order = factory.create(request(item("P1", 5, "0.00")), "k", "h");

		assertThat(order.getTotalAmount()).isEqualByComparingTo("0.00");
	}

	private static CreateOrderRequest request(OrderItemRequest... items) {
		return new CreateOrderRequest("C1", List.of(items));
	}

	private static OrderItemRequest item(String productId, int quantity, String price) {
		return new OrderItemRequest(productId, quantity, new BigDecimal(price));
	}

}
