package com.example.orders.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.example.orders.domain.OrderStatus;
import com.example.orders.dto.CreateOrderRequest;
import com.example.orders.dto.OrderItemResponse;
import com.example.orders.dto.OrderResponse;
import com.example.orders.exception.IdempotencyKeyReuseException;
import com.example.orders.service.OrderCreationResult;
import com.example.orders.service.OrderCreationService;
import com.example.orders.service.OrderQueryService;
import com.example.orders.service.OrderStatusService;

@WebMvcTest(OrderController.class)
@Import(WebTestConfig.class)
class OrderControllerCreateTest {

	private static final String VALID_BODY = """
			{"customerId": "C1", "items": [{"productId": "P1", "quantity": 2, "unitPrice": 10.50}]}
			""";

	@Autowired
	MockMvc mvc;

	@MockitoBean
	OrderCreationService creation;

	@MockitoBean
	OrderQueryService queries;

	@MockitoBean
	OrderStatusService statuses;

	@Test
	void newOrderReturns201WithLocation() throws Exception {
		when(creation.create(any(CreateOrderRequest.class), eq("key-1")))
				.thenReturn(OrderCreationResult.created(response(42L)));

		mvc.perform(post("/api/v1/orders").header("Idempotency-Key", "key-1")
				.contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
				.andExpect(status().isCreated())
				.andExpect(header().string("Location", "/api/v1/orders/42"))
				.andExpect(jsonPath("$.id").value(42))
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.totalAmount").value(21.00))
				.andExpect(jsonPath("$.items[0].productId").value("P1"));
	}

	@Test
	void replayReturns200WithReplayedHeader() throws Exception {
		when(creation.create(any(CreateOrderRequest.class), eq("key-1")))
				.thenReturn(OrderCreationResult.replayed(response(42L)));

		mvc.perform(post("/api/v1/orders").header("Idempotency-Key", "key-1")
				.contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
				.andExpect(status().isOk())
				.andExpect(header().string("Idempotent-Replayed", "true"))
				.andExpect(jsonPath("$.id").value(42));
	}

	@Test
	void missingIdempotencyKeyReturns400() throws Exception {
		mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
				.andExpect(status().isBadRequest());

		verifyNoInteractions(creation);
	}

	@Test
	void blankIdempotencyKeyReturns400() throws Exception {
		mvc.perform(post("/api/v1/orders").header("Idempotency-Key", "  ")
				.contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
				.andExpect(status().isBadRequest());

		verifyNoInteractions(creation);
	}

	@Test
	void overlongIdempotencyKeyReturns400() throws Exception {
		mvc.perform(post("/api/v1/orders").header("Idempotency-Key", "k".repeat(65))
				.contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
				.andExpect(status().isBadRequest());

		verifyNoInteractions(creation);
	}

	@Test
	void emptyItemsReturns400WithoutCallingTheService() throws Exception {
		mvc.perform(post("/api/v1/orders").header("Idempotency-Key", "key-1")
				.contentType(MediaType.APPLICATION_JSON).content("""
						{"customerId": "C1", "items": []}
						"""))
				.andExpect(status().isBadRequest());

		verify(creation, never()).create(any(), any());
	}

	@Test
	void invalidQuantityReturns400() throws Exception {
		mvc.perform(post("/api/v1/orders").header("Idempotency-Key", "key-1")
				.contentType(MediaType.APPLICATION_JSON).content("""
						{"customerId": "C1", "items": [{"productId": "P1", "quantity": 0, "unitPrice": 1.00}]}
						"""))
				.andExpect(status().isBadRequest());

		verifyNoInteractions(creation);
	}

	@Test
	void malformedJsonReturns400() throws Exception {
		mvc.perform(post("/api/v1/orders").header("Idempotency-Key", "key-1")
				.contentType(MediaType.APPLICATION_JSON).content("{not json"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void keyReusedWithDifferentPayloadReturns422() throws Exception {
		when(creation.create(any(CreateOrderRequest.class), eq("key-1")))
				.thenThrow(new IdempotencyKeyReuseException("key-1"));

		mvc.perform(post("/api/v1/orders").header("Idempotency-Key", "key-1")
				.contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
				.andExpect(status().isUnprocessableContent());
	}

	static OrderResponse response(Long id) {
		return new OrderResponse(id, "C1", OrderStatus.PENDING, new BigDecimal("21.00"),
				List.of(new OrderItemResponse("P1", 2, new BigDecimal("10.50"), new BigDecimal("21.00"))),
				Instant.parse("2026-12-18T10:00:00Z"), Instant.parse("2026-12-18T10:00:00Z"));
	}

}
