package going9.laptopgg.web.view;

import going9.laptopgg.advice.ConditionKeys;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Builds internal links from the canonical condition query serialization. */
public final class ConditionUrls {
    public static final Set<String> ALL_CONDITION_KEYS = ConditionKeys.ALL;

    private ConditionUrls() {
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
}
