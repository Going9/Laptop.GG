package going9.laptopgg.web;

import jakarta.servlet.http.HttpServletRequest;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * HMAC-SHA256 pseudonym for an in-memory rate-limit bucket.
 * The per-process random key changes on every restart; raw addresses are never stored or logged.
 */
public final class ClientKeys {
    private static final byte[] PROCESS_KEY = new byte[32];
    private static final String ALGORITHM = "HmacSHA256";

    static {
        new SecureRandom().nextBytes(PROCESS_KEY);
    }

    private ClientKeys() {
    }

    public static String of(HttpServletRequest request) {
        String address = request == null ? null : request.getRemoteAddr();
        if (address == null || address.isBlank()) {
            address = "unknown";
        }
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(PROCESS_KEY, ALGORITHM));
            byte[] digest = mac.doFinal(address.trim().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (java.security.GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC unavailable", ex);
        }
    }
}
