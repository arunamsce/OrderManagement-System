package com.example.orders.web;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.orders.config.OrderProperties;
import com.example.orders.domain.OrderStatus;
import com.example.orders.dto.CreateOrderRequest;
import com.example.orders.dto.OrderResponse;
import com.example.orders.dto.PageResponse;
import com.example.orders.dto.UpdateStatusRequest;
import com.example.orders.exception.InvalidRequestException;
import com.example.orders.service.OrderCreationResult;
import com.example.orders.service.OrderCreationService;
import com.example.orders.service.OrderQueryService;
import com.example.orders.service.OrderStatusService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Orders")
public class OrderController {

	static final String IDEMPOTENCY_KEY = "Idempotency-Key";
	static final String REPLAYED = "Idempotent-Replayed";
	private static final int MAX_KEY_LENGTH = 64;

	private final OrderCreationService creation;
	private final OrderQueryService queries;
	private final OrderStatusService statuses;
	private final OrderProperties properties;

	public OrderController(OrderCreationService creation, OrderQueryService queries, OrderStatusService statuses,
			OrderProperties properties) {
		this.creation = creation;
		this.queries = queries;
		this.statuses = statuses;
		this.properties = properties;
	}

	@PostMapping
	@Operation(summary = "Place an order (idempotent)",
			description = "Retrying with the same Idempotency-Key and payload returns the existing order.",
			responses = {
					@ApiResponse(responseCode = "201", description = "Order created"),
					@ApiResponse(responseCode = "200",
							description = "Replay of an earlier request (header Idempotent-Replayed: true)"),
					@ApiResponse(responseCode = "400", description = "Invalid body or Idempotency-Key"),
					@ApiResponse(responseCode = "422", description = "Key already used with a different payload") })
	public ResponseEntity<OrderResponse> create(
			@Parameter(description = "Unique key per logical order, 1 to 64 characters", example = "order-2026-0001")
			@RequestHeader(IDEMPOTENCY_KEY) String idempotencyKey,
			@Valid @RequestBody CreateOrderRequest request) {
		if (idempotencyKey.isBlank() || idempotencyKey.length() > MAX_KEY_LENGTH) {
			throw new InvalidRequestException(
					"%s must be between 1 and %d characters".formatted(IDEMPOTENCY_KEY, MAX_KEY_LENGTH));
		}
		OrderCreationResult result = creation.create(request, idempotencyKey);
		OrderResponse order = result.order();
		if (result.created()) {
			return ResponseEntity.created(URI.create("/api/v1/orders/" + order.id())).body(order);
		}
		return ResponseEntity.status(HttpStatus.OK).header(REPLAYED, "true").body(order);
	}

	@GetMapping("/{id}")
	@Operation(summary = "Get an order by ID",
			responses = { @ApiResponse(responseCode = "200", description = "Order found"),
					@ApiResponse(responseCode = "404", description = "Order not found") })
	public OrderResponse get(@PathVariable Long id) {
		return queries.get(id);
	}

	@GetMapping
	@Operation(summary = "List orders, newest first",
			description = "Optional status filter; size defaults to 20 and is capped at 100.")	public PageResponse<OrderResponse> list(@RequestParam(required = false) OrderStatus status,
			@RequestParam(defaultValue = "0") int page, @RequestParam(required = false) Integer size) {
		var pagination = properties.pagination();
		int pageSize = size == null ? pagination.defaultSize() : size;
		if (page < 0) {
			throw new InvalidRequestException("page must be 0 or greater");
		}
		if (pageSize < 1 || pageSize > pagination.maxSize()) {
			throw new InvalidRequestException("size must be between 1 and %d".formatted(pagination.maxSize()));
		}
		return queries.list(status, page, pageSize);
	}

	@PatchMapping("/{id}/status")
	@Operation(summary = "Move an order one step forward",
			description = "Allowed: PENDING to PROCESSING to SHIPPED to DELIVERED. Use the cancel endpoint to cancel.",
			responses = { @ApiResponse(responseCode = "200", description = "Status updated"),
					@ApiResponse(responseCode = "400", description = "Invalid or CANCELLED target"),
					@ApiResponse(responseCode = "404", description = "Order not found"),
					@ApiResponse(responseCode = "409", description = "Illegal transition") })
	public OrderResponse updateStatus(@PathVariable Long id, @Valid @RequestBody UpdateStatusRequest request) {
		return statuses.updateStatus(id, request.status());
	}

	@PostMapping("/{id}/cancel")
	@Operation(summary = "Cancel an order (only while PENDING)",
			responses = { @ApiResponse(responseCode = "200", description = "Cancelled (or already cancelled)"),
					@ApiResponse(responseCode = "404", description = "Order not found"),
					@ApiResponse(responseCode = "409", description = "Order is no longer PENDING") })
	public OrderResponse cancel(@PathVariable Long id) {
		return statuses.cancel(id);
	}

}
