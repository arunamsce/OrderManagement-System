package com.example.orders.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public record CreateOrderRequest(
		@NotBlank @Size(max = 64) String customerId,
		@NotEmpty @Size(max = 100) List<@Valid OrderItemRequest> items) {
}
