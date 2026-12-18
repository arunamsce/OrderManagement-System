package com.example.orders.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

	@Bean
	OpenAPI ordersOpenApi() {
		return new OpenAPI().info(new Info()
				.title("Order Management API")
				.version("v1")
				.description("Place orders idempotently, track and update their status, and cancel pending orders."));
	}

}
