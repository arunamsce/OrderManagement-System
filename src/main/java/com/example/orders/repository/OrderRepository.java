package com.example.orders.repository;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.orders.domain.Order;
import com.example.orders.domain.OrderStatus;

public interface OrderRepository extends JpaRepository<Order, Long> {

	Optional<Order> findByIdempotencyKey(String idempotencyKey);

	Page<Order> findByStatus(OrderStatus status, Pageable pageable);

	/**
	 * Atomic compare-and-set on the status. Returns 1 when the order was in {@code from}, otherwise 0.
	 */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE Order o SET o.status = :to, o.updatedAt = :now
			WHERE o.id = :id AND o.status = :from
			""")
	int transition(@Param("id") Long id, @Param("from") OrderStatus from, @Param("to") OrderStatus to,
			@Param("now") Instant now);

	/**
	 * Promotes at most {@code limit} PENDING orders created at or before {@code cutoff}, oldest first.
	 * Returns the number of orders promoted.
	 */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query(value = """
			UPDATE orders SET status = 'PROCESSING', updated_at = :now
			WHERE status = 'PENDING' AND created_at <= :cutoff
			ORDER BY created_at
			LIMIT :limit
			""", nativeQuery = true)
	int promotePending(@Param("cutoff") Instant cutoff, @Param("now") Instant now, @Param("limit") int limit);

}
