package com.example.orders.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Component;

import com.example.orders.domain.Order;
import com.example.orders.domain.OrderItem;
import com.example.orders.dto.CreateOrderRequest;
import com.example.orders.dto.OrderItemRequest;

@Component
public class OrderFactory {

	private static final int MONEY_SCALE = 2;

	private final Clock clock;

	public OrderFactory(Clock clock) {
		this.clock = clock;
	}

	public Order create(CreateOrderRequest request, String idempotencyKey, String requestHash) {
		Instant now = clock.instant();
		var items = request.items().stream().map(this::toItem).toList();
		BigDecimal total = items.stream().map(OrderItem::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);

		Order order = new Order(request.customerId(), idempotencyKey, requestHash, total, now);
		items.forEach(order::addItem);
		return order;
	}

	private OrderItem toItem(OrderItemRequest item) {
		return new OrderItem(item.productId(), item.quantity(), item.unitPrice().setScale(MONEY_SCALE));
	}

}
