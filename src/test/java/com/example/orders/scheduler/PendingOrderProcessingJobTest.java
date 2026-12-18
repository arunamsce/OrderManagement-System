package com.example.orders.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.transaction.PlatformTransactionManager;

import com.example.orders.config.OrderProperties;
import com.example.orders.repository.OrderRepository;

class PendingOrderProcessingJobTest {

	private static final Instant NOW = Instant.parse("2026-12-18T10:00:00Z");
	private static final Instant CUTOFF = NOW.minus(Duration.ofMinutes(5));
	private static final int BATCH = 500;

	private final OrderRepository repository = mock(OrderRepository.class);
	private final PendingOrderProcessingJob job = new PendingOrderProcessingJob(repository,
			new OrderProperties(new OrderProperties.Pagination(20, 100),
					new OrderProperties.Processing(true, Duration.ofMinutes(5), Duration.ofMinutes(5), BATCH)),
			Clock.fixed(NOW, ZoneOffset.UTC), mock(PlatformTransactionManager.class));

	@Test
	void usesCutoffOfNowMinusMinimumAge() {
		when(repository.promotePending(CUTOFF, NOW, BATCH)).thenReturn(3);

		assertThat(job.promoteEligibleOrders()).isEqualTo(3);

		verify(repository).promotePending(CUTOFF, NOW, BATCH);
	}

	@Test
	void emptyBacklogRunsOnce() {
		when(repository.promotePending(eq(CUTOFF), eq(NOW), anyInt())).thenReturn(0);

		assertThat(job.promoteEligibleOrders()).isZero();

		verify(repository, times(1)).promotePending(CUTOFF, NOW, BATCH);
	}

	@Test
	void fullBatchesAreRepeatedUntilAShortBatch() {
		when(repository.promotePending(CUTOFF, NOW, BATCH)).thenReturn(BATCH, BATCH, 120);

		assertThat(job.promoteEligibleOrders()).isEqualTo(BATCH + BATCH + 120);

		verify(repository, times(3)).promotePending(CUTOFF, NOW, BATCH);
	}

	@Test
	void backlogExactlyEqualToBatchSizeRunsAFinalEmptyBatch() {
		when(repository.promotePending(CUTOFF, NOW, BATCH)).thenReturn(BATCH, 0);

		assertThat(job.promoteEligibleOrders()).isEqualTo(BATCH);

		verify(repository, times(2)).promotePending(CUTOFF, NOW, BATCH);
	}

	@Test
	void jobCanBeDisabledByConfiguration() {
		ConditionalOnProperty condition = PendingOrderProcessingJob.class.getAnnotation(ConditionalOnProperty.class);

		assertThat(condition.prefix()).isEqualTo("app.orders.processing");
		assertThat(condition.name()).containsExactly("enabled");
		assertThat(condition.havingValue()).isEqualTo("true");
		assertThat(condition.matchIfMissing()).isTrue();
	}

}
