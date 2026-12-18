package com.example.orders.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.orders.dto.CreateOrderRequest;
import com.example.orders.dto.OrderItemRequest;

class RequestHasherTest {

	private final RequestHasher hasher = new RequestHasher();

	@Test
	void samePayloadGivesSameHash() {
		assertThat(hasher.hash(request("C1", item("P1", 2, "10.50"))))
				.isEqualTo(hasher.hash(request("C1", item("P1", 2, "10.50"))));
	}

	@Test
	void hashIsSha256Hex() {
		assertThat(hasher.hash(request("C1", item("P1", 1, "1.00")))).matches("[0-9a-f]{64}");
	}

	@Test
	void priceScaleDoesNotChangeTheHash() {
		assertThat(hasher.hash(request("C1", item("P1", 1, "10.5"))))
				.isEqualTo(hasher.hash(request("C1", item("P1", 1, "10.50"))));
	}

	@Test
	void anyFieldChangeChangesTheHash() {
		String base = hasher.hash(request("C1", item("P1", 2, "10.50")));

		assertThat(hasher.hash(request("C2", item("P1", 2, "10.50")))).isNotEqualTo(base);
		assertThat(hasher.hash(request("C1", item("P2", 2, "10.50")))).isNotEqualTo(base);
		assertThat(hasher.hash(request("C1", item("P1", 3, "10.50")))).isNotEqualTo(base);
		assertThat(hasher.hash(request("C1", item("P1", 2, "10.51")))).isNotEqualTo(base);
		assertThat(hasher.hash(request("C1", item("P1", 2, "10.50"), item("P3", 1, "1.00")))).isNotEqualTo(base);
	}

	@Test
	void fieldBoundariesAreUnambiguous() {
		assertThat(hasher.hash(request("ab", item("c", 1, "1.00"))))
				.isNotEqualTo(hasher.hash(request("a", item("bc", 1, "1.00"))));
	}

	private static CreateOrderRequest request(String customerId, OrderItemRequest... items) {
		return new CreateOrderRequest(customerId, List.of(items));
	}

	private static OrderItemRequest item(String productId, int quantity, String price) {
		return new OrderItemRequest(productId, quantity, new BigDecimal(price));
	}

}
