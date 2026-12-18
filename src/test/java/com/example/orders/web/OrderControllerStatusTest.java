package com.example.orders.web;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
import com.example.orders.dto.OrderResponse;
import com.example.orders.exception.InvalidRequestException;
import com.example.orders.exception.InvalidStatusTransitionException;
import com.example.orders.exception.OrderNotFoundException;
import com.example.orders.service.OrderCreationService;
import com.example.orders.service.OrderQueryService;
import com.example.orders.service.OrderStatusService;

@WebMvcTest(OrderController.class)
@Import(WebTestConfig.class)
class OrderControllerStatusTest {

	@Autowired
	MockMvc mvc;

	@MockitoBean
	OrderCreationService creation;

	@MockitoBean
	OrderQueryService queries;

	@MockitoBean
	OrderStatusService statuses;

	@Test
	void validStatusUpdateReturns200() throws Exception {
		when(statuses.updateStatus(5L, OrderStatus.SHIPPED)).thenReturn(order(OrderStatus.SHIPPED));

		mvc.perform(patch("/api/v1/orders/5/status").contentType(MediaType.APPLICATION_JSON)
				.content("{\"status\": \"SHIPPED\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("SHIPPED"));
	}

	@Test
	void invalidTransitionReturns409() throws Exception {
		when(statuses.updateStatus(5L, OrderStatus.SHIPPED))
				.thenThrow(new InvalidStatusTransitionException(5L, OrderStatus.PENDING, OrderStatus.SHIPPED));

		mvc.perform(patch("/api/v1/orders/5/status").contentType(MediaType.APPLICATION_JSON)
				.content("{\"status\": \"SHIPPED\"}"))
				.andExpect(status().isConflict());
	}

	@Test
	void cancelThroughStatusUpdateReturns400() throws Exception {
		when(statuses.updateStatus(5L, OrderStatus.CANCELLED))
				.thenThrow(new InvalidRequestException("Use the cancel operation to cancel an order"));

		mvc.perform(patch("/api/v1/orders/5/status").contentType(MediaType.APPLICATION_JSON)
				.content("{\"status\": \"CANCELLED\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void unknownOrderOnStatusUpdateReturns404() throws Exception {
		when(statuses.updateStatus(9L, OrderStatus.PROCESSING)).thenThrow(new OrderNotFoundException(9L));

		mvc.perform(patch("/api/v1/orders/9/status").contentType(MediaType.APPLICATION_JSON)
				.content("{\"status\": \"PROCESSING\"}"))
				.andExpect(status().isNotFound());
	}

	@Test
	void missingOrUnknownStatusValueReturns400() throws Exception {
		mvc.perform(patch("/api/v1/orders/5/status").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isBadRequest());
		mvc.perform(patch("/api/v1/orders/5/status").contentType(MediaType.APPLICATION_JSON)
				.content("{\"status\": \"BOGUS\"}"))
				.andExpect(status().isBadRequest());

		verifyNoInteractions(statuses);
	}

	@Test
	void cancelReturns200() throws Exception {
		when(statuses.cancel(5L)).thenReturn(order(OrderStatus.CANCELLED));

		mvc.perform(post("/api/v1/orders/5/cancel"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CANCELLED"));
	}

	@Test
	void cancelAfterProcessingStartedReturns409() throws Exception {
		when(statuses.cancel(5L)).thenThrow(new InvalidStatusTransitionException(5L, OrderStatus.PROCESSING));

		mvc.perform(post("/api/v1/orders/5/cancel")).andExpect(status().isConflict());
	}

	@Test
	void cancelOfUnknownOrderReturns404() throws Exception {
		when(statuses.cancel(9L)).thenThrow(new OrderNotFoundException(9L));

		mvc.perform(post("/api/v1/orders/9/cancel")).andExpect(status().isNotFound());
	}

	@Test
	void errorsAreProblemJsonWithTheMessage() throws Exception {
		when(statuses.cancel(9L)).thenThrow(new OrderNotFoundException(9L));

		mvc.perform(post("/api/v1/orders/9/cancel"))
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.detail").value("Order 9 not found"));
	}

	private static OrderResponse order(OrderStatus status) {
		return new OrderResponse(5L, "C1", status, new BigDecimal("1.00"), List.of(),
				Instant.parse("2026-12-18T10:00:00Z"), Instant.parse("2026-12-18T10:00:00Z"));
	}

}
