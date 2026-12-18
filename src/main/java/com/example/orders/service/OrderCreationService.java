package com.example.orders.service;

import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.orders.domain.Order;
import com.example.orders.dto.CreateOrderRequest;
import com.example.orders.exception.IdempotencyKeyReuseException;
import com.example.orders.repository.OrderRepository;

/**
 * Creates orders idempotently. This class is deliberately not {@code @Transactional}: the insert runs in its own
 * short transaction so that a duplicate-key failure (a concurrent twin request) can be handled after rollback,
 * by re-reading the winner's order in a fresh transaction.
 */
@Service
public class OrderCreationService {

	private final OrderRepository orders;
	private final OrderFactory factory;
	private final RequestHasher hasher;
	private final TransactionTemplate writeTx;
	private final TransactionTemplate readTx;

	public OrderCreationService(OrderRepository orders, OrderFactory factory, RequestHasher hasher,
			PlatformTransactionManager transactionManager) {
		this.orders = orders;
		this.factory = factory;
		this.hasher = hasher;
		this.writeTx = new TransactionTemplate(transactionManager);
		this.readTx = new TransactionTemplate(transactionManager);
		this.readTx.setReadOnly(true);
	}

	public OrderCreationResult create(CreateOrderRequest request, String idempotencyKey) {
		String hash = hasher.hash(request);

		Optional<OrderCreationResult> replay = findExisting(idempotencyKey, hash);
		if (replay.isPresent()) {
			return replay.get();
		}

		try {
			return writeTx.execute(status -> {
				Order saved = orders.save(factory.create(request, idempotencyKey, hash));
				return OrderCreationResult.created(OrderMapper.toResponse(saved));
			});
		}
		catch (DataIntegrityViolationException duplicate) {
			return findExisting(idempotencyKey, hash).orElseThrow(() -> duplicate);
		}
	}

	private Optional<OrderCreationResult> findExisting(String idempotencyKey, String hash) {
		return readTx.execute(status -> orders.findByIdempotencyKey(idempotencyKey).map(existing -> {
			if (!existing.getRequestHash().equals(hash)) {
				throw new IdempotencyKeyReuseException(idempotencyKey);
			}
			return OrderCreationResult.replayed(OrderMapper.toResponse(existing));
		}));
	}

}
