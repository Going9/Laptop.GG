package going9.laptopgg.web;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class CatalogSearch {
    private static final List<Map.Entry<String, String>> SYNONYMS = List.of(
            Map.entry("omnibook", "옴니북"),
            Map.entry("vivobook", "비보북"),
            Map.entry("ideapad", "아이디어패드"),
            Map.entry("thinkpad", "씽크패드"),
            Map.entry("macbook", "맥북"),
            Map.entry("galaxy", "갤럭시"),
            Map.entry("gram", "그램"),
            Map.entry("slim", "슬림"),
            Map.entry("omen", "오멘"),
            Map.entry("book", "북"),
            Map.entry("air", "에어"));

    private CatalogSearch() {
    }

    static boolean matches(String name, String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        String normalizedName = normalize(name);
        List<String> tokens = new ArrayList<>();
        for (String raw : query.strip().split("[\\s\\-‐‑‒–—―]+")) {
            String token = normalize(raw);
            if (!token.isEmpty()) {
                tokens.add(token);
            }
        }
        if (tokens.isEmpty()) {
            return true;
        }
        for (String token : tokens) {
            if (!normalizedName.contains(token)) {
                return false;
            }
        }
        return true;
    }

    static String normalize(String value) {
        if (value == null) {
            return "";
        }
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[\\s\\-‐‑‒–—―]+", "");
        for (Map.Entry<String, String> synonym : SYNONYMS) {
            normalized = normalized.replace(synonym.getKey(), synonym.getValue());
        }
        return normalized;
    }
}
