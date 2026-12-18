package com.example.orders.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.orders")
public record OrderProperties(Pagination pagination, Processing processing) {

	public record Pagination(int defaultSize, int maxSize) {
	}

	public record Processing(boolean enabled, Duration fixedDelay, Duration minPendingAge, int batchSize) {
	}

}
