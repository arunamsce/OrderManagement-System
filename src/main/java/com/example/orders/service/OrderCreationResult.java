package com.example.orders.service;

import com.example.orders.dto.OrderResponse;

public record OrderCreationResult(OrderResponse order, boolean created) {

	public static OrderCreationResult created(OrderResponse order) {
		return new OrderCreationResult(order, true);
	}

	public static OrderCreationResult replayed(OrderResponse order) {
		return new OrderCreationResult(order, false);
	}

}
