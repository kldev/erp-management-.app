package erp.shared.domain;

import java.security.SecureRandom;
import java.util.UUID;

/**
 * Creates identifiers of version 7 (RFC 9562). They start with the time, so new rows land at the
 * end of an index. {@link UUID#randomUUID()} gives version 4, which is spread all over it.
 */
public final class Uuid7 {

    private static final SecureRandom RANDOM = new SecureRandom();

    private Uuid7() {}

    public static UUID create() {
        return at(System.currentTimeMillis());
    }

    static UUID at(long epochMillis) {
        long high = (epochMillis << 16) | 0x7000L | RANDOM.nextInt(1 << 12);
        long low = (RANDOM.nextLong() >>> 2) | 0x8000_0000_0000_0000L;
        return new UUID(high, low);
    }
}
