package going9.laptopgg.ai;

import going9.laptopgg.recommendation.Condition;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Component
public class NeedsTemplateCatalog {
    private static final String RESOURCE = "/going9/laptopgg/ai/needs-template.json";
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final Set<String> CATEGORY_METADATA_KEYS = Set.of("id", "name", "when", "must", "want");
    private static final Set<String> CATEGORY_EXTRA_KEYS = Set.of("purpose", "asWeight");
    private static final Set<String> NON_CONDITION_FIELDS = Set.of("carry", "os", "license", "priority", "charger");

    private final List<Field> fields;
    private final Map<String, Field> fieldsByKey;
    private final List<Category> categories;
    private final Map<String, Category> categoriesById;

    public NeedsTemplateCatalog() {
        this(readResource());
    }

    private NeedsTemplateCatalog(String json) {
        JsonNode root;
        try {
            root = MAPPER.readTree(json);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("needs-template.json is not valid JSON", ex);
        }
        if (root == null || !root.isObject()) {
            throw new IllegalArgumentException("needs-template.json must be a JSON object");
        }
        this.fields = parseFields(root.get("fields"));
        validateConditionKeys(fields);
        this.fieldsByKey = indexFields(fields);
        this.categories = parseCategories(root.get("categories"), fieldsByKey);
        this.categoriesById = indexCategories(categories);
    }

    static NeedsTemplateCatalog fromJson(String json) {
        return new NeedsTemplateCatalog(json);
    }

    static NeedsTemplateCatalog fromJson(JsonNode root) {
        return new NeedsTemplateCatalog(MAPPER.writeValueAsString(root));
    }

    public List<Field> fields() {
        return fields;
    }

    public List<Category> categories() {
        return categories;
    }

    public Map<String, Field> fieldsByKey() {
        return fieldsByKey;
    }

    public Map<String, Category> categoriesById() {
        return categoriesById;
    }

    public Field field(String key) {
        return fieldsByKey.get(key);
    }

    public Category category(String id) {
        return categoriesById.get(id);
    }

    public Object parseValue(String fieldKey, String raw) {
        Field field = fieldsByKey.get(fieldKey);
        if (field == null) {
            throw new IllegalArgumentException("INVALID_VALUE");
        }
        return parseValue(field, raw);
    }

    private static Object parseValue(Field field, String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("INVALID_VALUE");
        }
        return switch (field.type()) {
            case MIN, MAX -> {
                List<Double> numbers = NeedsTemplateNumbers.parse(raw);
                if (numbers.size() != 1) {
                    throw new IllegalArgumentException("INVALID_VALUE");
                }
                double value = numbers.get(0);
                if ("형".equals(field.unit())) {
                    value = Math.floor(value);
                }
                if (value < field.min() || value > field.max()) {
                    throw new IllegalArgumentException("OUT_OF_RANGE");
                }
                yield value == Math.rint(value)
                        ? (Object) Long.valueOf((long) value)
                        : (Object) Double.valueOf(value);
            }
            case ENUM, ENUM_LIST -> {
                String value = raw.trim();
                if (!field.values().contains(value)) {
                    throw new IllegalArgumentException("INVALID_VALUE");
                }
                yield value;
            }
            case BOOLEAN -> {
                String value = raw.trim().toLowerCase(java.util.Locale.ROOT);
                if (!"true".equals(value) && !"false".equals(value)) {
                    throw new IllegalArgumentException("INVALID_VALUE");
                }
                yield Boolean.valueOf(value);
            }
        };
    }

    public String schemaJson() {
        List<String> fieldKeys = fields.stream().map(Field::key).toList();
        List<String> categoryIds = categories.stream().map(Category::id).toList();
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("category", nullableEnum("string", categoryIds));
        properties.put("also", Map.of(
                "type", "array",
                "items", Map.of("type", "string", "enum", categoryIds)));
        properties.put("budget", Map.of(
                "type", List.of("object", "null"),
                "additionalProperties", false,
                "properties", Map.of(
                        "value", Map.of("type", "integer"),
                        "quote", Map.of("type", "string")),
                "required", List.of("value", "quote")));
        properties.put("changes", Map.of(
                "type", "array",
                "items", Map.of(
                        "type", "object",
                        "additionalProperties", false,
                        "properties", Map.of(
                                "field", Map.of("type", "string", "enum", fieldKeys),
                                "value", Map.of("type", "string"),
                                "level", Map.of("type", "string", "enum", List.of("MUST", "WANT")),
                                "quote", Map.of("type", "string")),
                        "required", List.of("field", "value", "level", "quote"))));
        properties.put("unmatched", Map.of(
                "type", "array",
                "items", Map.of("type", "string")));
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.copyOf(properties.keySet()));
        schema.put("additionalProperties", false);
        return MAPPER.writeValueAsString(schema);
    }

    public String promptSuffixJson() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("fields", fields.stream().map(Field::toJson).toList());
        payload.put("categories", categories.stream().map(Category::toJson).toList());
        return MAPPER.writeValueAsString(payload);
    }

    private static Map<String, Object> nullableEnum(String type, List<String> values) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("type", List.of(type, "null"));
        List<String> enumValues = new ArrayList<>(values);
        enumValues.add(null);
        result.put("enum", enumValues);
        return result;
    }

    private static String readResource() {
        try (InputStream stream = NeedsTemplateCatalog.class.getResourceAsStream(RESOURCE)) {
            if (stream == null) {
                throw new IllegalStateException("Missing resource: " + RESOURCE);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read " + RESOURCE, ex);
        }
    }

    private static List<Field> parseFields(JsonNode node) {
        if (node == null || !node.isArray() || node.isEmpty()) {
            throw new IllegalArgumentException("fields must be a non-empty array");
        }
        List<Field> result = new ArrayList<>();
        Set<String> keys = new LinkedHashSet<>();
        for (int i = 0; i < node.size(); i++) {
            JsonNode item = node.get(i);
            if (!item.isObject()) {
                throw new IllegalArgumentException("fields[" + i + "] must be an object");
            }
            String key = requiredText(item, "key", "fields[" + i + "]");
            if (!keys.add(key)) {
                throw new IllegalArgumentException("duplicate field key: " + key);
            }
            FieldType type;
            try {
                type = FieldType.valueOf(requiredText(item, "type", "fields[" + i + "]"));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("fields[" + i + "] has unknown type");
            }
            String meaning = requiredText(item, "meaning", "fields[" + i + "]");
            String guide = requiredText(item, "guide", "fields[" + i + "]");
            String label = optionalText(item.get("label"));
            if (label == null) {
                label = meaning;
            }
            List<String> values = List.of();
            Double min = null;
            Double max = null;
            String unit = nullableText(item.get("unit"));
            boolean quoteNumber = item.has("quoteNumber") && item.get("quoteNumber").isBoolean()
                    && item.get("quoteNumber").asBoolean();
            List<String> quoteWords = parseQuoteWords(item.get("quoteWords"), key);
            switch (type) {
                case MIN, MAX -> {
                    min = requiredNumber(item, "min", "fields[" + i + "]");
                    max = requiredNumber(item, "max", "fields[" + i + "]");
                    if (min > max) {
                        throw new IllegalArgumentException("field " + key + " has min greater than max");
                    }
                }
                case ENUM, ENUM_LIST -> {
                    JsonNode valuesNode = item.get("values");
                    if (valuesNode == null || !valuesNode.isArray() || valuesNode.isEmpty()) {
                        throw new IllegalArgumentException("field " + key + " requires non-empty values");
                    }
                    LinkedHashSet<String> unique = new LinkedHashSet<>();
                    for (JsonNode value : valuesNode) {
                        if (!value.isString() || value.asString().isBlank()) {
                            throw new IllegalArgumentException("field " + key + " has invalid enum value");
                        }
                        if (!unique.add(value.asString())) {
                            throw new IllegalArgumentException("field " + key + " has duplicate enum value");
                        }
                    }
                    values = List.copyOf(unique);
                }
                case BOOLEAN -> {
                }
            }
            Field field = new Field(key, type, values, min, max, unit, quoteNumber, meaning, guide, label,
                    List.of(), quoteWords);
            List<Option> options = parseOptions(item.get("options"), field, "fields[" + i + "]");
            result.add(new Field(key, type, values, min, max, unit, quoteNumber, meaning, guide, label,
                    options, quoteWords));
        }
        return List.copyOf(result);
    }

    private static List<Option> parseOptions(JsonNode node, Field field, String context) {
        if (node == null) {
            return List.of();
        }
        if (!node.isArray()) {
            throw new IllegalArgumentException(context + ".options must be an array");
        }
        if (node.isEmpty()) {
            return List.of();
        }
        List<Option> result = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        int index = 0;
        for (JsonNode item : node) {
            if (!item.isObject()) {
                throw new IllegalArgumentException(context + ".options[" + index + "] must be an object");
            }
            String value = requiredText(item, "value", context + ".options[" + index + "]");
            String label = requiredText(item, "label", context + ".options[" + index + "]");
            JsonNode conditionNode = item.get("condition");
            String condition = conditionNode != null && conditionNode.isString() && !conditionNode.asString().isBlank()
                    ? conditionNode.asString() : label;
            if (!seen.add(value)) {
                throw new IllegalArgumentException(context + " has duplicate option value: " + value);
            }
            try {
                parseValue(field, value);
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException(context + ".options[" + index + "] is invalid: " + value, ex);
            }
            result.add(new Option(value, label, condition));
            index++;
        }
        return List.copyOf(result);
    }

    private static void validateConditionKeys(List<Field> fields) {
        for (Field field : fields) {
            if (!NON_CONDITION_FIELDS.contains(field.key()) && Condition.fromKey(field.key()).isEmpty()) {
                throw new IllegalArgumentException("field " + field.key() + " has no matching Condition");
            }
        }
    }

    private static List<String> parseQuoteWords(JsonNode node, String key) {
        if (node == null || node.isNull()) {
            return List.of();
        }
        if (!node.isArray()) {
            throw new IllegalArgumentException("field " + key + " quoteWords must be an array");
        }
        LinkedHashSet<String> words = new LinkedHashSet<>();
        for (JsonNode item : node) {
            if (!item.isString() || item.asString().isBlank()) {
                throw new IllegalArgumentException("field " + key + " has invalid quoteWords");
            }
            if (!words.add(item.asString())) {
                throw new IllegalArgumentException("field " + key + " has duplicate quoteWords");
            }
        }
        return List.copyOf(words);
    }

    private static Map<String, Field> indexFields(List<Field> fields) {
        Map<String, Field> result = new LinkedHashMap<>();
        for (Field field : fields) {
            result.put(field.key(), field);
        }
        return Collections.unmodifiableMap(result);
    }

    private static List<Category> parseCategories(JsonNode node, Map<String, Field> fieldsByKey) {
        if (node == null || !node.isArray() || node.isEmpty()) {
            throw new IllegalArgumentException("categories must be a non-empty array");
        }
        List<Category> result = new ArrayList<>();
        Set<String> ids = new LinkedHashSet<>();
        for (int i = 0; i < node.size(); i++) {
            JsonNode item = node.get(i);
            if (!item.isObject()) {
                throw new IllegalArgumentException("categories[" + i + "] must be an object");
            }
            String context = "categories[" + i + "]";
            String id = requiredText(item, "id", context);
            if (!ids.add(id)) {
                throw new IllegalArgumentException("duplicate category id: " + id);
            }
            String name = requiredText(item, "name", context);
            String when = requiredText(item, "when", context);
            Map<String, Object> values = new LinkedHashMap<>();
            Map<String, Object> must = parseValueMap(item.get("must"), "categories[" + i + "].must", fieldsByKey);
            Map<String, Object> want = parseValueMap(item.get("want"), "categories[" + i + "].want", fieldsByKey);
            Map<String, Object> extras = new LinkedHashMap<>();
            for (Map.Entry<String, JsonNode> entry : item.properties()) {
                String key = entry.getKey();
                if (CATEGORY_METADATA_KEYS.contains(key)) {
                    continue;
                }
                Field field = fieldsByKey.get(key);
                if (field != null) {
                    values.put(key, validateFieldValue(field, entry.getValue(), context + "." + key));
                } else {
                    if (!CATEGORY_EXTRA_KEYS.contains(key)) {
                        throw new IllegalArgumentException(context + " has unknown field: " + key);
                    }
                    Object extra = toJavaValue(entry.getValue(), context + "." + key);
                    if (!(extra instanceof String text) || text.isBlank()) {
                        throw new IllegalArgumentException(context + "." + key + " must be a non-empty string");
                    }
                    extras.put(key, extra);
                }
            }
            result.add(new Category(id, name, when, Collections.unmodifiableMap(values),
                    must, want, Collections.unmodifiableMap(extras)));
        }
        return List.copyOf(result);
    }

    private static Map<String, Object> parseValueMap(
            JsonNode node, String context, Map<String, Field> fieldsByKey) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (node == null || node.isNull()) {
            return Collections.unmodifiableMap(result);
        }
        if (!node.isObject()) {
            throw new IllegalArgumentException(context + " must be an object");
        }
        for (Map.Entry<String, JsonNode> entry : node.properties()) {
            Field field = fieldsByKey.get(entry.getKey());
            if (field == null) {
                throw new IllegalArgumentException(context + " has unknown field: " + entry.getKey());
            }
            result.put(entry.getKey(), validateFieldValue(field, entry.getValue(), context + "." + entry.getKey()));
        }
        return Collections.unmodifiableMap(result);
    }

    private static Object validateFieldValue(Field field, JsonNode node, String context) {
        if (node == null || node.isNull()) {
            throw new IllegalArgumentException(context + " must not be null");
        }
        return switch (field.type()) {
            case MIN, MAX -> {
                if (!node.isNumber()) {
                    throw new IllegalArgumentException(context + " must be a number");
                }
                double value = node.asDouble();
                if (!Double.isFinite(value) || value < field.min() || value > field.max()) {
                    throw new IllegalArgumentException(context + " is out of range");
                }
                yield value == Math.rint(value) ? (Object) Long.valueOf((long) value) : (Object) Double.valueOf(value);
            }
            case ENUM -> {
                if (!node.isString() || !field.values().contains(node.asString())) {
                    throw new IllegalArgumentException(context + " is not an allowed enum value");
                }
                yield node.asString();
            }
            case ENUM_LIST -> {
                if (!node.isArray()) {
                    throw new IllegalArgumentException(context + " must be an array");
                }
                List<String> values = new ArrayList<>();
                for (JsonNode value : node) {
                    if (!value.isString() || !field.values().contains(value.asString())) {
                        throw new IllegalArgumentException(context + " has an invalid enum value");
                    }
                    values.add(value.asString());
                }
                yield List.copyOf(values);
            }
            case BOOLEAN -> {
                if (!node.isBoolean()) {
                    throw new IllegalArgumentException(context + " must be a boolean");
                }
                yield node.asBoolean();
            }
        };
    }

    private static Object toJavaValue(JsonNode node, String context) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isString()) {
            return node.asString();
        }
        if (node.isBoolean()) {
            return node.asBoolean();
        }
        if (node.isIntegralNumber()) {
            return node.asLong();
        }
        if (node.isNumber()) {
            return node.asDouble();
        }
        if (node.isArray()) {
            List<Object> result = new ArrayList<>();
            for (JsonNode item : node) {
                result.add(toJavaValue(item, context));
            }
            return List.copyOf(result);
        }
        throw new IllegalArgumentException(context + " has unsupported value type");
    }

    private static Map<String, Category> indexCategories(List<Category> categories) {
        Map<String, Category> result = new LinkedHashMap<>();
        for (Category category : categories) {
            result.put(category.id(), category);
        }
        return Collections.unmodifiableMap(result);
    }

    private static String requiredText(JsonNode node, String field, String context) {
        JsonNode value = node.get(field);
        if (value == null || !value.isString() || value.asString().isBlank()) {
            throw new IllegalArgumentException(context + "." + field + " must be a non-empty string");
        }
        return value.asString();
    }

    private static String nullableText(JsonNode node) {
        return node != null && node.isString() ? node.asString() : null;
    }

    private static String optionalText(JsonNode node) {
        if (node == null || !node.isString() || node.asString().isBlank()) {
            return null;
        }
        return node.asString();
    }

    private static double requiredNumber(JsonNode node, String field, String context) {
        JsonNode value = node.get(field);
        if (value == null || !value.isNumber()) {
            throw new IllegalArgumentException(context + "." + field + " must be a number");
        }
        double parsed = value.asDouble();
        if (!Double.isFinite(parsed)) {
            throw new IllegalArgumentException(context + "." + field + " must be finite");
        }
        return parsed;
    }

    public enum FieldType {
        MIN,
        MAX,
        ENUM,
        ENUM_LIST,
        BOOLEAN
    }

    public record Field(
            String key,
            FieldType type,
            List<String> values,
            Double min,
            Double max,
            String unit,
            boolean quoteNumber,
            String meaning,
            String guide,
            String label,
            List<Option> options,
            List<String> quoteWords
    ) {
        public Option option(String value) {
            String expected = String.valueOf(value);
            for (Option option : options) {
                if (Objects.equals(option.value(), expected)) {
                    return option;
                }
            }
            return null;
        }

        public Map<String, Object> toJson() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("key", key);
            result.put("type", type.name());
            if (!values.isEmpty()) {
                result.put("values", values);
            }
            if (min != null) {
                result.put("min", min);
            }
            if (max != null) {
                result.put("max", max);
            }
            if (unit != null) {
                result.put("unit", unit);
            }
            if (quoteNumber) {
                result.put("quoteNumber", true);
            }
            result.put("meaning", meaning);
            result.put("guide", guide);
            return result;
        }
    }

    public record Option(String value, String label, String condition) {
    }

    public record Category(
            String id,
            String name,
            String when,
            Map<String, Object> values,
            Map<String, Object> must,
            Map<String, Object> want,
            Map<String, Object> extras
    ) {
        public String purpose() {
            Object value = extras.get("purpose");
            return value == null ? null : String.valueOf(value);
        }

        public Map<String, Object> toJson() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("id", id);
            result.put("name", name);
            result.put("when", when);
            result.putAll(extras);
            result.putAll(values);
            result.put("must", must);
            result.put("want", want);
            return result;
        }
    }
}
