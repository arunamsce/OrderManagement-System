package com.example.orders.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.example.orders.domain.OrderStatus;

public record OrderResponse(
		Long id,
		String customerId,
		OrderStatus status,
		BigDecimal totalAmount,
		List<OrderItemResponse> items,
		Instant createdAt,
		Instant updatedAt) {
}
