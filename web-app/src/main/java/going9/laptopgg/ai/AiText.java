package going9.laptopgg.ai;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.Locale;
import java.util.regex.Pattern;

final class AiText {
    static final int MAX_LENGTH = 500;
    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private AiText() {
    }

    static String prepare(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("text must not be null");
        }
        String trimmed = raw.strip();
        if (trimmed.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("text must be at most " + MAX_LENGTH + " characters");
        }
        return removeControlCharacters(trimmed).strip();
    }

    private static String removeControlCharacters(String text) {
        StringBuilder cleaned = new StringBuilder(text.length());
        text.codePoints().forEach(codePoint -> {
            if (Character.isISOControl(codePoint)) {
                if (codePoint == '\n' || codePoint == '\r' || codePoint == '\t') {
                    cleaned.append(' ');
                }
                return;
            }
            if (Character.getType(codePoint) == Character.FORMAT) {
                return;
            }
            cleaned.appendCodePoint(codePoint);
        });
        return cleaned.toString();
    }

    static String cacheKey(String prepared) {
        String normalized = Normalizer.normalize(prepared, Normalizer.Form.NFKC)
                .strip()
                .toLowerCase(Locale.ROOT);
        normalized = WHITESPACE.matcher(normalized).replaceAll(" ");
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(normalized.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    static LocalDate seoulToday(Clock clock) {
        return LocalDate.ofInstant(clock.instant(), SEOUL);
    }

    static String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
