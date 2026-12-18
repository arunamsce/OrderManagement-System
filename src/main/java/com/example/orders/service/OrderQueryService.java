package com.example.orders.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.orders.domain.OrderStatus;
import com.example.orders.dto.OrderResponse;
import com.example.orders.dto.PageResponse;
import com.example.orders.exception.OrderNotFoundException;
import com.example.orders.repository.OrderRepository;

@Service
@Transactional(readOnly = true)
public class OrderQueryService {

	private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

	private final OrderRepository orders;

	public OrderQueryService(OrderRepository orders) {
		this.orders = orders;
	}

	public OrderResponse get(Long id) {
		return orders.findById(id).map(OrderMapper::toResponse).orElseThrow(() -> new OrderNotFoundException(id));
	}

	public PageResponse<OrderResponse> list(OrderStatus status, int page, int size) {
		var pageable = PageRequest.of(page, size, NEWEST_FIRST);
		var result = status == null ? orders.findAll(pageable) : orders.findByStatus(status, pageable);
		return PageResponse.of(result, OrderMapper::toResponse);
	}

}
