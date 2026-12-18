package com.example.orders.web;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;

import com.example.orders.config.OrderProperties;

/** Makes the real application.yml order properties available to {@code @WebMvcTest} slices. */
@TestConfiguration(proxyBeanMethods = false)
@EnableConfigurationProperties(OrderProperties.class)
class WebTestConfig {

}
