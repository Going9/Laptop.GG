package going9.laptopgg.ai;

import org.springframework.ai.converter.BeanOutputConverter;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class StrictJsonSchema {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final Map<String, Object> NULL_SCHEMA = Map.of("type", "null");

    private StrictJsonSchema() {
    }

    static String fromConverter(BeanOutputConverter<?> converter) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> schema = MAPPER.readValue(converter.getJsonSchema(), Map.class);
            harden(schema);
            schema.remove("$schema");
            return MAPPER.writeValueAsString(schema);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("Could not build strict JSON schema", ex);
        }
    }

    @SuppressWarnings("unchecked")
    private static void harden(Map<String, Object> schema) {
        schema.remove("format");
        if (schema.get("$defs") instanceof Map<?, ?> defs) {
            for (Object value : defs.values()) {
                if (value instanceof Map<?, ?> definition) {
                    harden((Map<String, Object>) definition);
                }
            }
        }
        if (!(schema.get("properties") instanceof Map<?, ?> rawProperties)) {
            return;
        }
        Map<String, Object> properties = (Map<String, Object>) rawProperties;
        schema.putIfAbsent("additionalProperties", false);
        Set<String> required = new LinkedHashSet<>();
        if (schema.get("required") instanceof List<?> existing) {
            for (Object value : existing) {
                if (value instanceof String name) {
                    required.add(name);
                }
            }
        }
        for (Map.Entry<String, Object> entry : properties.entrySet()) {
            if (!(entry.getValue() instanceof Map<?, ?> rawProperty)) {
                continue;
            }
            Map<String, Object> property = (Map<String, Object>) rawProperty;
            hardenProperty(property);
            if (!required.contains(entry.getKey())) {
                widenToNullable(property);
            }
        }
        schema.put("required", new ArrayList<>(properties.keySet()));
    }

    @SuppressWarnings("unchecked")
    private static void hardenProperty(Map<String, Object> property) {
        property.remove("format");
        if (property.get("items") instanceof Map<?, ?> items) {
            harden((Map<String, Object>) items);
        }
        if (property.get("properties") instanceof Map<?, ?> nested) {
            harden(property);
        }
    }

    @SuppressWarnings("unchecked")
    private static void widenToNullable(Map<String, Object> property) {
        Object type = property.get("type");
        if (type instanceof String typeName) {
            if (!"null".equals(typeName)) {
                property.put("type", new ArrayList<>(List.of(typeName, "null")));
            }
            return;
        }
        if (type instanceof List<?> typeList) {
            if (!typeList.contains("null")) {
                List<Object> widened = new ArrayList<>(typeList);
                widened.add("null");
                property.put("type", widened);
            }
            return;
        }
        if (property.get("anyOf") instanceof List<?> anyOf) {
            if (!anyOf.contains(NULL_SCHEMA)) {
                List<Object> widened = new ArrayList<>(anyOf);
                widened.add(NULL_SCHEMA);
                property.put("anyOf", widened);
            }
            return;
        }
        if (property.containsKey("$ref")) {
            Map<String, Object> refBranch = new LinkedHashMap<>(property);
            property.clear();
            property.put("anyOf", new ArrayList<>(List.of(refBranch, NULL_SCHEMA)));
        }
    }
}
