package dev.myatlas.shared;

import java.security.SecureRandom;
import java.util.UUID;

/**
 * Application-generated primary keys: UUID version 7 (RFC 9562, PLAN-DATABASE §4, D-6). The 48-bit millisecond
 * timestamp keeps B-tree inserts mostly sequential; the rest is random. IDs are opaque to clients.
 */
public final class Ids {

	private static final SecureRandom RANDOM = new SecureRandom();

	private Ids() {
	}

	public static UUID newId() {
		return fromMillis(System.currentTimeMillis());
	}

	static UUID fromMillis(long epochMillis) {
		long randomA = RANDOM.nextLong();
		long randomB = RANDOM.nextLong();
		long most = (epochMillis << 16) | 0x7000L | (randomA & 0x0FFFL);
		long least = (randomB & 0x3FFF_FFFF_FFFF_FFFFL) | 0x8000_0000_0000_0000L;
		return new UUID(most, least);
	}

}
