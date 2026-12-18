package com.example.orders.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import org.springframework.stereotype.Component;

import com.example.orders.dto.CreateOrderRequest;

/** Produces a stable fingerprint of an order request, used to detect idempotency key reuse. */
@Component
public class RequestHasher {

	public String hash(CreateOrderRequest request) {
		StringBuilder canonical = new StringBuilder();
		append(canonical, request.customerId());
		request.items().forEach(item -> {
			append(canonical, item.productId());
			append(canonical, String.valueOf(item.quantity()));
			append(canonical, item.unitPrice().setScale(2, RoundingMode.UNNECESSARY).toPlainString());
		});
		return sha256Hex(canonical.toString());
	}

	// Length-prefixing keeps field boundaries unambiguous ("ab"+"c" vs "a"+"bc").
	private static void append(StringBuilder sb, String value) {
		sb.append(value.length()).append(':').append(value).append(';');
	}

	private static String sha256Hex(String value) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 is not available", e);
		}
	}

}
