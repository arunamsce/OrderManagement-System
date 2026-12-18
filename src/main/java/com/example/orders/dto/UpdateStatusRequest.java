package com.example.orders.dto;

import com.example.orders.domain.OrderStatus;

import jakarta.validation.constraints.NotNull;

public record UpdateStatusRequest(@NotNull OrderStatus status) {
}
