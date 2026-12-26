package going9.laptopgg.web.view;

import going9.laptopgg.advice.NeedsForm;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Builds internal links from the canonical condition query serialization. */
public final class ConditionUrls {
    public static final List<String> CONDITION_ORDER = List.of(
            "budget", "purpose", "also", "carry", "os", "license", "priority", "charger",
            "maxWeight", "minRam", "ramUpgrade", "minStorage", "minScreen", "maxScreen", "must");
    public static final Set<String> ALL_CONDITION_KEYS = Set.of(
            "budget", "purpose", "also", "carry", "os", "license", "priority", "charger",
            "maxWeight", "minRam", "ramUpgrade", "minStorage", "minScreen", "maxScreen", "must",
            "useCase", "maxWeightKg", "screenSizes");
    public static final Set<String> CHECK_VISIBLE_KEYS = Set.of(
            "budget", "purpose", "also", "carry", "os");

    private ConditionUrls() {
    }

    public static String withConditions(String path, NeedsForm form) {
        return withConditions(path, form.toQueryParams());
    }

    public static String withIdAndConditions(String path, long id, NeedsForm form) {
        Map<String, List<String>> params = new LinkedHashMap<>();
        params.put("id", List.of(String.valueOf(id)));
        params.putAll(form.toQueryParams());
        return withConditions(path, params);
    }

    public static String withConditions(String path, Map<String, List<String>> params) {
        MultiValueMap<String, String> query = new LinkedMultiValueMap<>();
        params.forEach((key, values) -> {
            if (values == null) {
                return;
            }
            for (String value : values) {
                if (value != null) {
                    query.add(key, value);
                }
            }
        });
        return UriComponentsBuilder.fromPath(path)
                .queryParams(query)
                .build()
                .encode()
                .toUriString();
    }

    public static Map<String, List<String>> distinctConditionParams(
            NeedsForm form, Set<String> blankProvidedKeys) {
        Map<String, List<String>> canonical = form.toQueryParams();
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (String key : CONDITION_ORDER) {
            if (canonical.containsKey(key)) {
                result.put(key, distinct(canonical.get(key)));
            } else if (blankProvidedKeys != null && blankProvidedKeys.contains(key)) {
                result.put(key, List.of(""));
            }
        }
        return result;
    }

    public static Map<String, List<String>> withoutVisibleCheckKeys(Map<String, List<String>> params) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        params.forEach((key, values) -> {
            if (!CHECK_VISIBLE_KEYS.contains(key)) {
                result.put(key, new ArrayList<>(values));
            }
        });
        return result;
    }

    public static Map<String, List<String>> withIdAndQuery(
            long id, Map<String, List<String>> params, String query) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        result.put("id", List.of(String.valueOf(id)));
        result.putAll(params);
        if (query != null && !query.isBlank()) {
            result.put("q", List.of(query));
        }
        return result;
    }

    private static List<String> distinct(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return List.copyOf(new LinkedHashSet<>(values));
    }
}
