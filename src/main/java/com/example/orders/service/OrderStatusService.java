package com.example.orders.service;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.orders.domain.Order;
import com.example.orders.domain.OrderStatus;
import com.example.orders.dto.OrderResponse;
import com.example.orders.exception.InvalidRequestException;
import com.example.orders.exception.InvalidStatusTransitionException;
import com.example.orders.exception.OrderNotFoundException;
import com.example.orders.repository.OrderRepository;

/**
 * Every change is a single conditional UPDATE ("set status = new where id = ? and status = expected"), so two
 * competing changes to the same order cannot both succeed and no read-modify-write window exists.
 */
@Service
@Transactional
public class OrderStatusService {

	private final OrderRepository orders;
	private final Clock clock;

	public OrderStatusService(OrderRepository orders, Clock clock) {
		this.orders = orders;
		this.clock = clock;
	}

	public OrderResponse updateStatus(Long id, OrderStatus target) {
		if (target == OrderStatus.CANCELLED) {
			throw new InvalidRequestException("Use the cancel operation to cancel an order");
		}
		var expected = target.predecessor();
		if (expected.isPresent() && orders.transition(id, expected.get(), target, clock.instant()) == 1) {
			return reload(id);
		}
		Order current = orders.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
		throw new InvalidStatusTransitionException(id, current.getStatus(), target);
	}

	public OrderResponse cancel(Long id) {
		if (orders.transition(id, OrderStatus.PENDING, OrderStatus.CANCELLED, clock.instant()) == 1) {
			return reload(id);
		}
		Order current = orders.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
		if (current.getStatus() == OrderStatus.CANCELLED) {
			return OrderMapper.toResponse(current);
		}
		throw new InvalidStatusTransitionException(id, current.getStatus());
	}

	private OrderResponse reload(Long id) {
		return orders.findById(id).map(OrderMapper::toResponse).orElseThrow(() -> new OrderNotFoundException(id));
	}

}
