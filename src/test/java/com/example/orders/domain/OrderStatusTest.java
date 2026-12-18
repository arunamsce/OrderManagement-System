package com.example.orders.domain;

import static com.example.orders.domain.OrderStatus.CANCELLED;
import static com.example.orders.domain.OrderStatus.DELIVERED;
import static com.example.orders.domain.OrderStatus.PENDING;
import static com.example.orders.domain.OrderStatus.PROCESSING;
import static com.example.orders.domain.OrderStatus.SHIPPED;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

class OrderStatusTest {

	private record Step(OrderStatus from, OrderStatus to) {
	}

	private static final Set<Step> ALLOWED = Set.of(
			new Step(PENDING, PROCESSING),
			new Step(PROCESSING, SHIPPED),
			new Step(SHIPPED, DELIVERED));

	static Stream<Arguments> everyPair() {
		return Stream.of(OrderStatus.values())
				.flatMap(from -> Stream.of(OrderStatus.values()).map(to -> Arguments.of(from, to)));
	}

	@ParameterizedTest(name = "{0} -> {1}")
	@MethodSource("everyPair")
	void onlyTheThreeForwardStepsAreAllowed(OrderStatus from, OrderStatus to) {
		assertThat(from.canTransitionTo(to)).isEqualTo(ALLOWED.contains(new Step(from, to)));
	}

	@ParameterizedTest
	@EnumSource(value = OrderStatus.class, names = { "DELIVERED", "CANCELLED" })
	void terminalStatusesHaveNoNextStatus(OrderStatus status) {
		assertThat(status.next()).isEmpty();
	}

	@Test
	void nextFollowsTheFulfilmentSequence() {
		assertThat(PENDING.next()).contains(PROCESSING);
		assertThat(PROCESSING.next()).contains(SHIPPED);
		assertThat(SHIPPED.next()).contains(DELIVERED);
	}

	@ParameterizedTest
	@EnumSource(OrderStatus.class)
	void onlyPendingOrdersAreCancellable(OrderStatus status) {
		assertThat(status.isCancellable()).isEqualTo(status == PENDING);
	}

	@Test
	void predecessorIsTheInverseOfNext() {
		Stream.of(OrderStatus.values()).forEach(from -> from.next()
				.ifPresent(to -> assertThat(to.predecessor()).contains(from)));
		assertThat(PENDING.predecessor()).isEmpty();
		assertThat(CANCELLED.predecessor()).isEmpty();
	}

	@Test
	void cancelledIsNeverAReachableForwardStep() {
		Stream.of(OrderStatus.values()).forEach(from -> assertThat(from.canTransitionTo(CANCELLED)).isFalse());
	}

}
