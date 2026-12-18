package com.example.orders.web;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.example.orders.domain.OrderStatus;
import com.example.orders.dto.OrderResponse;
import com.example.orders.dto.PageResponse;
import com.example.orders.exception.OrderNotFoundException;
import com.example.orders.service.OrderCreationService;
import com.example.orders.service.OrderQueryService;
import com.example.orders.service.OrderStatusService;

@WebMvcTest(OrderController.class)
@Import(WebTestConfig.class)
class OrderControllerQueryTest {

	@Autowired
	MockMvc mvc;

	@MockitoBean
	OrderCreationService creation;

	@MockitoBean
	OrderQueryService queries;

	@MockitoBean
	OrderStatusService statuses;

	@Test
	void getReturnsOrder() throws Exception {
		when(queries.get(42L)).thenReturn(OrderControllerCreateTest.response(42L));

		mvc.perform(get("/api/v1/orders/42"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(42))
				.andExpect(jsonPath("$.customerId").value("C1"))
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.createdAt").value("2026-12-18T10:00:00Z"))
				.andExpect(jsonPath("$.items.length()").value(1));
	}

	@Test
	void getUnknownOrderReturns404() throws Exception {
		when(queries.get(99L)).thenThrow(new OrderNotFoundException(99L));

		mvc.perform(get("/api/v1/orders/99")).andExpect(status().isNotFound());
	}

	@Test
	void getWithNonNumericIdReturns400() throws Exception {
		mvc.perform(get("/api/v1/orders/abc")).andExpect(status().isBadRequest());
	}

	@Test
	void listUsesDefaultsOfFirstPageAndTwentyItems() throws Exception {
		when(queries.list(null, 0, 20)).thenReturn(emptyPage());

		mvc.perform(get("/api/v1/orders")).andExpect(status().isOk());

		verify(queries).list(null, 0, 20);
	}

	@Test
	void listPassesStatusFilterAndPagingToTheService() throws Exception {
		when(queries.list(OrderStatus.SHIPPED, 1, 20)).thenReturn(new PageResponse<>(
				List.of(OrderControllerCreateTest.response(7L)), 1, 20, 45, 3));

		mvc.perform(get("/api/v1/orders").param("status", "SHIPPED").param("page", "1").param("size", "20"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.page").value(1))
				.andExpect(jsonPath("$.totalElements").value(45))
				.andExpect(jsonPath("$.totalPages").value(3));
	}

	@Test
	void invalidStatusReturns400() throws Exception {
		mvc.perform(get("/api/v1/orders").param("status", "BOGUS")).andExpect(status().isBadRequest());

		verifyNoInteractions(queries);
	}

	@Test
	void sizeAboveTheMaximumReturns400() throws Exception {
		mvc.perform(get("/api/v1/orders").param("size", "500")).andExpect(status().isBadRequest());

		verifyNoInteractions(queries);
	}

	@Test
	void sizeOfExactlyTheMaximumIsAccepted() throws Exception {
		when(queries.list(null, 0, 100)).thenReturn(emptyPage());

		mvc.perform(get("/api/v1/orders").param("size", "100")).andExpect(status().isOk());
	}

	@Test
	void zeroSizeAndNegativePageReturn400() throws Exception {
		mvc.perform(get("/api/v1/orders").param("size", "0")).andExpect(status().isBadRequest());
		mvc.perform(get("/api/v1/orders").param("page", "-1")).andExpect(status().isBadRequest());

		verifyNoInteractions(queries);
	}

	private static PageResponse<OrderResponse> emptyPage() {
		return new PageResponse<>(List.of(), 0, 20, 0, 0);
	}

}
