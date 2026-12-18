package com.example.orders.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.stream.Stream;

import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.ArgumentsProvider;
import org.junit.jupiter.params.provider.ArgumentsSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.example.orders.domain.OrderStatus;
import com.example.orders.exception.IdempotencyKeyReuseException;
import com.example.orders.exception.InvalidRequestException;
import com.example.orders.exception.InvalidStatusTransitionException;
import com.example.orders.exception.OrderDomainException;
import com.example.orders.exception.OrderNotFoundException;
import com.example.orders.service.OrderCreationService;
import com.example.orders.service.OrderQueryService;
import com.example.orders.service.OrderStatusService;

@WebMvcTest(OrderController.class)
@Import(WebTestConfig.class)
class GlobalExceptionHandlerTest {

	@Autowired
	MockMvc mvc;

	@MockitoBean
	OrderCreationService creation;

	@MockitoBean
	OrderQueryService queries;

	@MockitoBean
	OrderStatusService statuses;

	@ParameterizedTest
	@ArgumentsSource(DomainExceptions.class)
	void everyDomainExceptionMapsToItsStatusAsProblemJson(OrderDomainException exception, int expectedStatus)
			throws Exception {
		when(statuses.cancel(1L)).thenThrow(exception);

		mvc.perform(post("/api/v1/orders/1/cancel"))
				.andExpect(status().is(expectedStatus))
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(expectedStatus))
				.andExpect(jsonPath("$.detail").value(exception.getMessage()));
	}

	static class DomainExceptions implements ArgumentsProvider {

		@Override
		public Stream<? extends Arguments> provideArguments(ExtensionContext context) {
			return Stream.of(
					Arguments.of(new OrderNotFoundException(1L), 404),
					Arguments.of(new InvalidStatusTransitionException(1L, OrderStatus.PROCESSING), 409),
					Arguments.of(new IdempotencyKeyReuseException("k"), 422),
					Arguments.of(new InvalidRequestException("bad"), 400));
		}

	}

}
