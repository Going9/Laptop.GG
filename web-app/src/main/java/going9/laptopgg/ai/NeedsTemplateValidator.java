package going9.laptopgg.ai;

import going9.laptopgg.ai.NeedsTemplateCatalog.Category;
import going9.laptopgg.ai.NeedsTemplateCatalog.Field;
import going9.laptopgg.ai.NeedsTemplateCatalog.FieldType;
import going9.laptopgg.ai.NeedsTemplatePreviewResponse.Downgraded;
import going9.laptopgg.ai.NeedsTemplatePreviewResponse.Dropped;
import going9.laptopgg.recommendation.Chips;
import going9.laptopgg.recommendation.OsChoice;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class NeedsTemplateValidator {
    private static final Pattern NUMBER_WITH_UNIT = Pattern.compile(
            "(?<![0-9.])([0-9][0-9,]*(?:\\.[0-9]+)?)\\s*(테라바이트|테라|만원|만|인치|형|니트|그램|[A-Za-z%]+)?",
            Pattern.CASE_INSENSITIVE);
    private static final String SCREEN_UNIT = "형";
    private static final String WEIGHT_UNIT = "kg";
    private static final String GPU_TIER_FIELD = "gpuTier";
    private static final String OS_FIELD = "os";
    private static final String CARRY_FIELD = "carry";
    private static final Pattern WEIGHT_RANGE_WORD = Pattern.compile("초반|중반|후반|대");
    private static final String MEANINGLESS_VALUE = "MEANINGLESS_VALUE";
    private static final String QUOTE_WORD_MISSING = "QUOTE_WORD_MISSING";
    private static final Set<String> QUOTE_WORD_DOWNGRADE_FIELDS = Set.of("cpuTier", "gpuTier", "asTier");
    private static final Set<String> BRAND_FIELDS = Set.of("brandInclude", "brandExclude");
    private static final Set<String> CATEGORY_ALWAYS_FIELDS = Set.of(OS_FIELD, CARRY_FIELD);

    private NeedsTemplateValidator() {
    }

    static Validation validate(String text, NeedsTemplateDraft draft, NeedsTemplateCatalog catalog) {
        String normalizedSentence = normalizeForQuote(text);
        List<Dropped> dropped = new ArrayList<>();
        List<Downgraded> downgraded = new ArrayList<>();

        String category = category(draft.category(), dropped, catalog);
        List<String> also = alsoCategories(draft.also(), category, dropped, catalog);
        Integer budget = budget(draft.budget(), normalizedSentence, dropped, downgraded);

        LinkedHashMap<String, MutableField> fields = new LinkedHashMap<>();
        for (Field field : catalog.fields()) {
            fields.put(field.key(), new MutableField());
        }

        String asWeight = null;
        if (category != null) {
            Category primary = catalog.category(category);
            for (Map.Entry<String, Object> entry : primary.values().entrySet()) {
                MutableField target = fields.get(entry.getKey());
                target.must = entry.getValue();
                target.want = null;
                target.source = Source.CATEGORY.name();
            }
            for (Map.Entry<String, Object> entry : primary.must().entrySet()) {
                MutableField target = fields.get(entry.getKey());
                target.must = entry.getValue();
                target.source = Source.CATEGORY.name();
            }
            for (Map.Entry<String, Object> entry : primary.want().entrySet()) {
                MutableField target = fields.get(entry.getKey());
                target.want = entry.getValue();
                target.source = Source.CATEGORY.name();
            }
            Object weight = primary.extras().get("asWeight");
            if (weight != null) {
                asWeight = String.valueOf(weight);
            }
            for (String alsoId : also) {
                Category additional = catalog.category(alsoId);
                for (Map.Entry<String, Object> entry : additional.must().entrySet()) {
                    Field field = catalog.field(entry.getKey());
                    MutableField target = fields.get(entry.getKey());
                    target.must = harder(field, target.must, entry.getValue());
                    target.source = Source.CATEGORY.name();
                }
                for (Map.Entry<String, Object> entry : additional.want().entrySet()) {
                    Field field = catalog.field(entry.getKey());
                    MutableField target = fields.get(entry.getKey());
                    target.want = harder(field, target.want, entry.getValue());
                    target.source = Source.CATEGORY.name();
                }
            }
        }

        List<ValidChange> changes = changes(
                draft.changes(), normalizedSentence, dropped, downgraded, catalog, fields);
        List<String> unmatched = unmatched(draft.unmatched(), normalizedSentence, dropped);
        applyChanges(changes, fields, catalog);

        LinkedHashMap<String, NeedsTemplateResult.FieldValue> completed = new LinkedHashMap<>();
        for (Map.Entry<String, MutableField> entry : fields.entrySet()) {
            MutableField value = entry.getValue();
            completed.put(entry.getKey(), new NeedsTemplateResult.FieldValue(value.must, value.want, value.source));
        }
        NeedsTemplateResult result = new NeedsTemplateResult(
                Collections.unmodifiableMap(completed), category, also, budget, unmatched, asWeight);
        return new Validation(result, dropped, downgraded);
    }

    private static String category(String raw, List<Dropped> dropped, NeedsTemplateCatalog catalog) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        if (catalog.category(raw) == null) {
            dropped.add(new Dropped("category", raw, null, "INVALID_CATEGORY"));
            return null;
        }
        return raw;
    }

    private static List<String> alsoCategories(
            List<String> raw, String primary, List<Dropped> dropped, NeedsTemplateCatalog catalog) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        if (primary == null) {
            return List.of();
        }
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String value : raw) {
            if (value == null || value.isBlank() || value.equals(primary)) {
                continue;
            }
            if (catalog.category(value) == null) {
                dropped.add(new Dropped("also", value, null, "INVALID_CATEGORY"));
                continue;
            }
            if (result.contains(value)) {
                continue;
            }
            if (result.size() >= 3) {
                dropped.add(new Dropped("also", value, null, "TOO_MANY"));
                continue;
            }
            result.add(value);
        }
        return List.copyOf(result);
    }

    private static Integer budget(
            NeedsTemplateDraft.BudgetDraft draft,
            String normalizedSentence,
            List<Dropped> dropped,
            List<Downgraded> downgraded) {
        if (draft == null) {
            return null;
        }
        if (draft.value() == null || draft.value() <= 0) {
            dropped.add(new Dropped("budget", draft.value(), draft.quote(), "INVALID_VALUE"));
            return null;
        }
        String quoteError = quoteError(draft.quote(), normalizedSentence);
        if (quoteError != null) {
            dropped.add(new Dropped("budget", draft.value(), draft.quote(), quoteError));
            return null;
        }
        if (!containsNumber(draft.quote(), draft.value().doubleValue(), false, false)) {
            downgraded.add(new Downgraded("budget", draft.value(), draft.quote(), "QUOTE_NUMBER_MISSING"));
        }
        return draft.value();
    }

    private static List<ValidChange> changes(
            List<NeedsTemplateDraft.ChangeDraft> raw,
            String normalizedSentence,
            List<Dropped> dropped,
            List<Downgraded> downgraded,
            NeedsTemplateCatalog catalog,
            Map<String, MutableField> fields) {
        List<ValidChange> result = new ArrayList<>();
        if (raw == null) {
            return result;
        }
        for (NeedsTemplateDraft.ChangeDraft change : raw) {
            if (change == null) {
                continue;
            }
            Field field = change.field() == null ? null : catalog.field(change.field());
            if (field == null) {
                dropped.add(new Dropped(change.field(), change.value(), change.quote(), "UNKNOWN_FIELD"));
                continue;
            }
            String level = change.level() == null ? null : change.level().trim().toUpperCase(Locale.ROOT);
            if (!"MUST".equals(level) && !"WANT".equals(level)) {
                dropped.add(new Dropped(field.key(), change.value(), change.quote(), "INVALID_LEVEL"));
                continue;
            }
            String quoteError = quoteError(change.quote(), normalizedSentence,
                    BRAND_FIELDS.contains(field.key()) ? 1 : 2);
            if (quoteError != null) {
                dropped.add(new Dropped(field.key(), change.value(), change.quote(), quoteError));
                continue;
            }
            Object value;
            Integer chipTier = GPU_TIER_FIELD.equals(field.key())
                    ? Chips.gpuTier(null, change.quote(), change.quote())
                    : null;
            if (chipTier != null) {
                value = Long.valueOf(chipTier);
            } else {
                try {
                    value = parseValue(field, change.value());
                } catch (InvalidValueException ex) {
                    dropped.add(new Dropped(field.key(), change.value(), change.quote(), ex.reason));
                    continue;
                }
            }
            if (field.type() == FieldType.MIN && field.min() != null
                    && value instanceof Number number && number.doubleValue() <= field.min()) {
                dropped.add(new Dropped(field.key(), change.value(), change.quote(), MEANINGLESS_VALUE));
                continue;
            }
            if (!isSingleValue(field)
                    && isCategoryMustEcho(value, level, change.quote(), fields.get(field.key()))) {
                continue;
            }
            if (!field.quoteWords().isEmpty()
                    && !(GPU_TIER_FIELD.equals(field.key()) && chipTier != null)
                    && !hasQuoteWord(field, change.quote())) {
                if (QUOTE_WORD_DOWNGRADE_FIELDS.contains(field.key())) {
                    if ("MUST".equals(level)) {
                        downgraded.add(new Downgraded(field.key(), value, change.quote(), QUOTE_WORD_MISSING));
                        level = "WANT";
                    }
                } else {
                    dropped.add(new Dropped(field.key(), change.value(), change.quote(), QUOTE_WORD_MISSING));
                    continue;
                }
            }
            if (field.quoteNumber() && value instanceof Number number
                    && !quoteMatchesNumber(field, change.quote(), number.doubleValue())) {
                downgraded.add(new Downgraded(field.key(), value, change.quote(), "QUOTE_NUMBER_MISSING"));
                if ("MUST".equals(level)) {
                    level = "WANT";
                }
            }
            result.add(new ValidChange(field, value, level, change.quote()));
        }
        return result;
    }

    private static List<String> unmatched(
            List<String> raw, String normalizedSentence, List<Dropped> dropped) {
        List<String> result = new ArrayList<>();
        if (raw == null) {
            return result;
        }
        for (String value : raw) {
            if (value == null || value.isBlank()) {
                continue;
            }
            String error = quoteError(value, normalizedSentence);
            if (error != null) {
                dropped.add(new Dropped("unmatched", value, value, error));
                continue;
            }
            if (result.size() >= 5) {
                dropped.add(new Dropped("unmatched", value, value, "TOO_MANY"));
                continue;
            }
            result.add(value);
        }
        return result;
    }

    private static void applyChanges(
            List<ValidChange> changes, LinkedHashMap<String, MutableField> fields, NeedsTemplateCatalog catalog) {
        LinkedHashMap<String, List<ValidChange>> grouped = new LinkedHashMap<>();
        for (ValidChange change : changes) {
            grouped.computeIfAbsent(change.field().key(), ignored -> new ArrayList<>()).add(change);
        }
        for (Map.Entry<String, List<ValidChange>> entry : grouped.entrySet()) {
            Field field = catalog.field(entry.getKey());
            MutableField target = fields.get(entry.getKey());
            List<ValidChange> fieldChanges = entry.getValue();
            if (BRAND_FIELDS.contains(field.key())) {
                applyBrandChanges(fieldChanges, target);
                continue;
            }
            if (isSingleValue(field)) {
                String level = fieldChanges.stream().anyMatch(change -> "MUST".equals(change.level()))
                        ? "MUST" : fieldChanges.get(fieldChanges.size() - 1).level();
                Object value;
                if (field.type() == FieldType.ENUM_LIST) {
                    LinkedHashSet<String> values = new LinkedHashSet<>();
                    for (ValidChange change : fieldChanges) {
                        addListValues(values, change.value());
                    }
                    if (OS_FIELD.equals(field.key())
                            && values.contains(OsChoice.WINDOWS_SELF_INSTALL.name())) {
                        values.add(OsChoice.WINDOWS_PREINSTALLED.name());
                    }
                    value = List.copyOf(values);
                } else {
                    value = fieldChanges.get(fieldChanges.size() - 1).value();
                }
                if ("MUST".equals(level) && target.must != null && target.must.equals(value)
                        && (CATEGORY_ALWAYS_FIELDS.contains(field.key()) || !anyQuoteHasNumber(fieldChanges))) {
                    continue;
                }
                target.must = value;
                target.want = null;
                target.source = "MUST".equals(level) ? Source.USER_MUST.name() : Source.USER_WANT.name();
                continue;
            }
            ValidChange must = null;
            ValidChange want = null;
            for (ValidChange change : fieldChanges) {
                if ("MUST".equals(change.level())) {
                    must = change;
                } else {
                    want = change;
                }
            }
            if (must != null) {
                target.must = must.value();
                target.want = want == null ? null : want.value();
                target.source = Source.USER_MUST.name();
            } else {
                target.want = want.value();
                target.source = Source.USER_WANT.name();
            }
        }
    }

    private static void applyBrandChanges(List<ValidChange> fieldChanges, MutableField target) {
        List<ValidChange> mustChanges = new ArrayList<>();
        List<ValidChange> wantChanges = new ArrayList<>();
        for (ValidChange change : fieldChanges) {
            if ("MUST".equals(change.level())) {
                mustChanges.add(change);
            } else {
                wantChanges.add(change);
            }
        }
        if (!mustChanges.isEmpty()) {
            target.must = listValues(mustChanges);
            target.want = wantChanges.isEmpty() ? null : listValues(wantChanges);
            target.source = Source.USER_MUST.name();
        } else {
            target.want = listValues(wantChanges);
            target.source = Source.USER_WANT.name();
        }
    }

    private static List<String> listValues(List<ValidChange> changes) {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        for (ValidChange change : changes) {
            addListValues(values, change.value());
        }
        return List.copyOf(values);
    }

    private static boolean anyQuoteHasNumber(List<ValidChange> changes) {
        for (ValidChange change : changes) {
            if (!numbers(change.quote()).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isCategoryMustEcho(
            Object value, String level, String quote, MutableField categoryField) {
        if (!"MUST".equals(level) || categoryField.must == null
                || !categoryField.must.equals(value)) {
            return false;
        }
        return numbers(quote).isEmpty();
    }

    private static boolean hasQuoteWord(Field field, String quote) {
        String normalized = normalizeForQuote(quote);
        for (String word : field.quoteWords()) {
            if (normalized.contains(normalizeForQuote(word))) {
                return true;
            }
        }
        return false;
    }

    private static void addListValues(Set<String> target, Object value) {
        if (value instanceof List<?> list) {
            for (Object item : list) {
                target.add(String.valueOf(item));
            }
        } else {
            target.add(String.valueOf(value));
        }
    }

    private static boolean isSingleValue(Field field) {
        return field.type() == FieldType.ENUM || field.type() == FieldType.ENUM_LIST;
    }

    private static Object harder(Field field, Object current, Object incoming) {
        if (current == null) {
            return incoming;
        }
        if (incoming == null) {
            return current;
        }
        return switch (field.type()) {
            case MIN -> number(current) >= number(incoming) ? current : incoming;
            case MAX -> number(current) <= number(incoming) ? current : incoming;
            case ENUM_LIST -> {
                LinkedHashSet<Object> values = new LinkedHashSet<>();
                if (current instanceof List<?> currentList) {
                    values.addAll(currentList);
                } else {
                    values.add(current);
                }
                if (incoming instanceof List<?> incomingList) {
                    values.addAll(incomingList);
                } else {
                    values.add(incoming);
                }
                yield List.copyOf(values);
            }
            default -> current;
        };
    }

    private static double number(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        throw new IllegalArgumentException("numeric value expected");
    }

    private static Object parseValue(Field field, String raw) throws InvalidValueException {
        if (raw == null || raw.isBlank()) {
            throw new InvalidValueException("INVALID_VALUE");
        }
        return switch (field.type()) {
            case MIN, MAX -> {
                List<Double> numbers = numbers(raw);
                if (numbers.size() != 1) {
                    throw new InvalidValueException("INVALID_VALUE");
                }
                double value = numbers.get(0);
                if (SCREEN_UNIT.equals(field.unit())) {
                    value = Math.floor(value);
                }
                if (value < field.min() || value > field.max()) {
                    throw new InvalidValueException("OUT_OF_RANGE");
                }
                yield value == Math.rint(value) ? (Object) Long.valueOf((long) value) : (Object) Double.valueOf(value);
            }
            case ENUM -> {
                String value = raw.trim();
                if (!field.values().contains(value)) {
                    throw new InvalidValueException("INVALID_VALUE");
                }
                yield value;
            }
            case ENUM_LIST -> {
                List<String> values = new ArrayList<>();
                for (String part : raw.split("[,/]")) {
                    String value = part.trim();
                    if (value.isEmpty()) {
                        continue;
                    }
                    if (!field.values().contains(value)) {
                        throw new InvalidValueException("INVALID_VALUE");
                    }
                    values.add(value);
                }
                if (values.isEmpty()) {
                    throw new InvalidValueException("INVALID_VALUE");
                }
                yield values.size() == 1 ? values.get(0) : List.copyOf(values);
            }
            case BOOLEAN -> {
                String value = raw.trim().toLowerCase(Locale.ROOT);
                if (!"true".equals(value) && !"false".equals(value)) {
                    throw new InvalidValueException("INVALID_VALUE");
                }
                yield Boolean.valueOf(value);
            }
        };
    }

    private static String quoteError(String quote, String normalizedSentence) {
        return quoteError(quote, normalizedSentence, 2);
    }

    private static String quoteError(String quote, String normalizedSentence, int minLength) {
        if (quote == null || quote.isBlank()) {
            return "QUOTE_MISSING";
        }
        String normalizedQuote = normalizeForQuote(quote);
        if (normalizedQuote.length() < minLength) {
            return "QUOTE_TOO_SHORT";
        }
        if (!normalizedSentence.contains(normalizedQuote)) {
            return "QUOTE_NOT_IN_SENTENCE";
        }
        return null;
    }

    static String normalizeForQuote(String value) {
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC);
        StringBuilder builder = new StringBuilder(normalized.length());
        normalized.codePoints().forEach(codePoint -> {
            if (!Character.isWhitespace(codePoint) && !Character.isSpaceChar(codePoint)) {
                builder.appendCodePoint(codePoint);
            }
        });
        return builder.toString().toLowerCase(Locale.ROOT);
    }

    private static boolean quoteMatchesNumber(Field field, String quote, double value) {
        boolean kilograms = WEIGHT_UNIT.equals(field.unit());
        if (containsNumber(quote, value, SCREEN_UNIT.equals(field.unit()), kilograms)) {
            return true;
        }
        if (!kilograms
                || !WEIGHT_RANGE_WORD.matcher(Normalizer.normalize(quote, Normalizer.Form.NFKC)).find()) {
            return false;
        }
        for (double number : numbers(quote, kilograms)) {
            if (value >= number && value < number + 1.0) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsNumber(
            String quote, double value, boolean floorQuoteNumbers, boolean kilograms) {
        for (double number : numbers(quote, kilograms)) {
            double candidate = floorQuoteNumbers ? Math.floor(number) : number;
            if (Math.abs(candidate - value) <= 1e-9) {
                return true;
            }
        }
        return false;
    }

    private static List<Double> numbers(String text) {
        return numbers(text, false);
    }

    private static List<Double> numbers(String text, boolean kilograms) {
        List<Double> result = new ArrayList<>();
        Matcher matcher = NUMBER_WITH_UNIT.matcher(Normalizer.normalize(text, Normalizer.Form.NFKC));
        while (matcher.find()) {
            double value;
            try {
                value = Double.parseDouble(matcher.group(1).replace(",", ""));
            } catch (NumberFormatException ex) {
                continue;
            }
            String unit = matcher.group(2) == null ? "" : matcher.group(2).toLowerCase(Locale.ROOT);
            if ("tb".equals(unit) || "테라".equals(unit) || "테라바이트".equals(unit)) {
                value *= 1024.0;
            } else if ("만원".equals(unit) || "만".equals(unit)) {
                value *= 10_000.0;
            } else if (kilograms && ("g".equals(unit) || "그램".equals(unit))) {
                value /= 1000.0;
            }
            if (Double.isFinite(value)) {
                result.add(value);
            }
        }
        return result;
    }

    record Validation(
            NeedsTemplateResult result,
            List<Dropped> dropped,
            List<Downgraded> downgraded
    ) {
    }

    private enum Source {
        CATEGORY,
        USER_MUST,
        USER_WANT
    }

    private static final class MutableField {
        Object must;
        Object want;
        String source;
    }

    private record ValidChange(Field field, Object value, String level, String quote) {
    }

    private static final class InvalidValueException extends Exception {
        private final String reason;

        private InvalidValueException(String reason) {
            this.reason = reason;
        }
    }
}
