package com.example.orders.scheduler;

import java.time.Clock;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.orders.config.OrderProperties;
import com.example.orders.repository.OrderRepository;

/**
 * Moves PENDING orders to PROCESSING once they are at least {@code min-pending-age} old, in bounded batches.
 * Safe to run on several instances at once: the update only matches rows that are still PENDING.
 */
@Component
@ConditionalOnProperty(prefix = "app.orders.processing", name = "enabled", havingValue = "true",
		matchIfMissing = true)
public class PendingOrderProcessingJob {

	private static final Logger log = LoggerFactory.getLogger(PendingOrderProcessingJob.class);

	private final OrderRepository orders;
	private final OrderProperties.Processing config;
	private final Clock clock;
	private final TransactionTemplate tx;

	public PendingOrderProcessingJob(OrderRepository orders, OrderProperties properties, Clock clock,
			PlatformTransactionManager transactionManager) {
		this.orders = orders;
		this.config = properties.processing();
		this.clock = clock;
		this.tx = new TransactionTemplate(transactionManager);
	}

	@Scheduled(fixedDelayString = "${app.orders.processing.fixed-delay}")
	public void run() {
		promoteEligibleOrders();
	}

	/** Returns the total number of orders promoted by this run. */
	int promoteEligibleOrders() {
		Instant now = clock.instant();
		Instant cutoff = now.minus(config.minPendingAge());
		int total = 0;
		int promoted;
		do {
			promoted = tx.execute(status -> orders.promotePending(cutoff, now, config.batchSize()));
			total += promoted;
		}
		while (promoted == config.batchSize());

		if (total > 0) {
			log.info("Promoted {} pending orders to PROCESSING", total);
		}
		return total;
	}

}
