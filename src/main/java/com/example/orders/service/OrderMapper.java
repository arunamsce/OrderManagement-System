package com.example.orders.service;

import com.example.orders.domain.Order;
import com.example.orders.domain.OrderItem;
import com.example.orders.dto.OrderItemResponse;
import com.example.orders.dto.OrderResponse;

public final class OrderMapper {

	private OrderMapper() {
	}

	public static OrderResponse toResponse(Order order) {
		var items = order.getItems().stream().map(OrderMapper::toResponse).toList();
		return new OrderResponse(order.getId(), order.getCustomerId(), order.getStatus(), order.getTotalAmount(), items,
				order.getCreatedAt(), order.getUpdatedAt());
	}

	private static OrderItemResponse toResponse(OrderItem item) {
		return new OrderItemResponse(item.getProductId(), item.getQuantity(), item.getUnitPrice(), item.lineTotal());
	}

}
