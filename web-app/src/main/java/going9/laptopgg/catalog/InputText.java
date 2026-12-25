package going9.laptopgg.catalog;

/** Shared validation for administrator-entered text. Line breaks are the only control characters allowed. */
public final class InputText {
    public static final int SEARCH_MAX_LENGTH = 100;

    private InputText() {
    }

    public static boolean hasForbiddenControl(String value) {
        if (value == null) {
            return false;
        }
        for (int i = 0; i < value.length(); ) {
            int codePoint = value.codePointAt(i);
            if ((codePoint == 0 || Character.isISOControl(codePoint))
                    && codePoint != '\n' && codePoint != '\r') {
                return true;
            }
            i += Character.charCount(codePoint);
        }
        return false;
    }

    public static String sanitize(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        StringBuilder cleaned = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); ) {
            int codePoint = value.codePointAt(i);
            if (!Character.isISOControl(codePoint)) {
                cleaned.appendCodePoint(codePoint);
            }
            i += Character.charCount(codePoint);
        }
        String result = cleaned.toString().trim();
        if (maxLength >= 0 && result.length() > maxLength) {
            int end = maxLength;
            if (end > 0 && Character.isHighSurrogate(result.charAt(end - 1))) {
                end--;
            }
            result = result.substring(0, end).trim();
        }
        return result;
    }

    public static void requireNoControl(String value, String label) {
        if (hasForbiddenControl(value)) {
            throw new IllegalArgumentException(label + "에는 제어 문자를 입력할 수 없어요.");
        }
    }
}
