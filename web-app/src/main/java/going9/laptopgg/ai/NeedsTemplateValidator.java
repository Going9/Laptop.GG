package going9.laptopgg.ai;

import going9.laptopgg.ai.NeedsTemplateCatalog.Field;
import going9.laptopgg.ai.NeedsTemplatePreviewResponse.Downgraded;
import going9.laptopgg.ai.NeedsTemplatePreviewResponse.Dropped;
import going9.laptopgg.recommendation.Chips;
import going9.laptopgg.recommendation.OsChoice;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

final class NeedsTemplateValidator {
    private static final String SCREEN_UNIT = "형";
    private static final String WEIGHT_UNIT = "kg";
    private static final String GPU_TIER_FIELD = "gpuTier";
    private static final String OS_FIELD = "os";
    private static final String CARRY_FIELD = "carry";
    private static final Pattern WEIGHT_RANGE_WORD = Pattern.compile("초반|중반|후반|대");
    private static final String MEANINGLESS_VALUE = "MEANINGLESS_VALUE";
    private static final String QUOTE_WORD_MISSING = "QUOTE_WORD_MISSING";
    private static final String DIRECTION_MISMATCH = "DIRECTION_MISMATCH";
    private static final Set<String> BRAND_FIELDS = Set.of("brandInclude", "brandExclude");
    private static final Set<String> CATEGORY_ALWAYS_FIELDS = Set.of(OS_FIELD, CARRY_FIELD);
    private static final Set<String> DROP_ON_GUESS_FIELDS =
            Set.of("ramUpgrade", "usbC", "charger", "license", "priority", OS_FIELD);
    private static final List<String> AS_TIER_ONE_WORDS = List.of("국내", "대기업", "삼성", "엘지", "lg");
    private static final List<String> SCREEN_LOWER_WORDS = List.of("이상", "최소", "부터", "넘는");
    private static final List<String> SCREEN_UPPER_WORDS = List.of("이하", "까지", "최대");
    private static final List<String> SCREEN_RANGE_WORDS = List.of("사이", "~", "에서");

    private NeedsTemplateValidator() {
    }

    static Validation validate(String text, NeedsTemplateDraft draft, NeedsTemplateCatalog catalog) {
        String normalizedSentence = normalizeForQuote(text);
        List<Dropped> dropped = new ArrayList<>();
        List<Downgraded> downgraded = new ArrayList<>();

        String category = category(draft.category(), dropped, catalog);
        List<String> also = alsoCategories(draft.also(), category, dropped, catalog);
        Integer budget = budget(draft.budget(), normalizedSentence, dropped, downgraded);
        NeedsTemplateResult base = NeedsTemplateMerger.merge(catalog, category, also, List.of());
        List<NeedsTemplateMerger.Change> changes = changes(
                draft.changes(), normalizedSentence, dropped, downgraded, catalog, base);
        List<String> unmatched = unmatched(draft.unmatched(), normalizedSentence, dropped);

        NeedsTemplateResult merged = NeedsTemplateMerger.merge(catalog, category, also, changes);
        NeedsTemplateResult result = new NeedsTemplateResult(
                merged.fields(), category, also, budget, unmatched, merged.asWeight());
        return new Validation(result, changes, dropped, downgraded);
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
            if (value == null || value.isBlank() || value.equals(primary)
                    || NeedsTemplateMerger.samePurpose(catalog, primary, value)) {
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

    private static List<NeedsTemplateMerger.Change> changes(
            List<NeedsTemplateDraft.ChangeDraft> raw,
            String normalizedSentence,
            List<Dropped> dropped,
            List<Downgraded> downgraded,
            NeedsTemplateCatalog catalog,
            NeedsTemplateResult base) {
        List<PendingChange> pending = new ArrayList<>();
        if (raw != null) {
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
                if (field.type() == NeedsTemplateCatalog.FieldType.MIN && field.min() != null
                        && value instanceof Number number && number.doubleValue() <= field.min()) {
                    dropped.add(new Dropped(field.key(), change.value(), change.quote(), MEANINGLESS_VALUE));
                    continue;
                }
                if ("asTier".equals(field.key()) && value instanceof Number number
                        && number.doubleValue() == 1.0 && !allowsAsTierOne(change.quote())) {
                    value = 2L;
                }
                if (isScreenDirectionMismatch(field, change.quote())) {
                    dropped.add(new Dropped(field.key(), change.value(), change.quote(), DIRECTION_MISMATCH));
                    continue;
                }
                if (!isSingleValue(field)
                        && isCategoryNumberEcho(value, level, change.quote(), base.fields().get(field.key()))) {
                    continue;
                }
                boolean hasWord = hasQuoteWord(field, change.quote())
                        || ("asTier".equals(field.key()) && allowsAsTierOne(change.quote()));
                Integer sentenceChipTier = GPU_TIER_FIELD.equals(field.key())
                        ? Chips.gpuTier(null, normalizedSentence, normalizedSentence)
                        : null;
                boolean guessed = isGuess(field, value, change.quote(), normalizedSentence,
                        hasWord, chipTier, sentenceChipTier);
                pending.add(new PendingChange(field, value, change.value(), level, change.quote(), guessed));
            }
        }
        Map<String, Set<String>> guessedFieldsByQuote = new LinkedHashMap<>();
        for (PendingChange change : pending) {
            if (!change.guessed()) {
                continue;
            }
            guessedFieldsByQuote
                    .computeIfAbsent(normalizeForQuote(change.quote()), ignored -> new LinkedHashSet<>())
                    .add(change.field().key());
        }
        List<ValidChange> valid = new ArrayList<>();
        for (PendingChange change : pending) {
            Field field = change.field();
            Object value = change.value();
            String level = change.level();
            String quote = change.quote();
            if (change.guessed()) {
                boolean tooManyGuesses = guessedFieldsByQuote
                        .getOrDefault(normalizeForQuote(quote), Set.of()).size() >= 3;
                if (tooManyGuesses
                        || DROP_ON_GUESS_FIELDS.contains(field.key())
                        || !isGuessStricterThanCategory(field, value, base.fields().get(field.key()))) {
                    dropped.add(new Dropped(field.key(), change.rawValue(), quote, QUOTE_WORD_MISSING));
                    continue;
                }
                if ("MUST".equals(level)) {
                    downgraded.add(new Downgraded(field.key(), value, quote, QUOTE_WORD_MISSING));
                }
                level = NeedsTemplateMerger.Change.GUESS;
            } else if (field.quoteNumber() && value instanceof Number number
                    && !quoteMatchesNumber(field, quote, normalizedSentence, number.doubleValue())) {
                downgraded.add(new Downgraded(field.key(), value, quote, "QUOTE_NUMBER_MISSING"));
                if ("MUST".equals(level)) {
                    level = "WANT";
                }
            }
            valid.add(new ValidChange(field, value, level, quote));
        }
        return mergeChanges(valid, catalog, base);
    }

    private static boolean isGuess(
            Field field,
            Object value,
            String quote,
            String sentence,
            boolean hasWord,
            Integer quoteChipTier,
            Integer sentenceChipTier) {
        if (field.quoteWords().isEmpty()) {
            return false;
        }
        if (GPU_TIER_FIELD.equals(field.key()) && quoteChipTier != null) {
            return false;
        }
        if (hasWord) {
            return false;
        }
        if (value instanceof Number number) {
            boolean kilograms = WEIGHT_UNIT.equals(field.unit());
            boolean floorNumbers = SCREEN_UNIT.equals(field.unit());
            if (containsNumber(quote, number.doubleValue(), floorNumbers, kilograms)) {
                return false;
            }
            if (field.unit() != null && !field.unit().isBlank()) {
                if (NeedsTemplateNumbers.hasNumberWithUnit(quote, field.unit(), kilograms)) {
                    return false;
                }
                if (NeedsTemplateNumbers.containsNumberWithUnit(
                        sentence, number.doubleValue(), field.unit(), kilograms)) {
                    return false;
                }
            }
            if (GPU_TIER_FIELD.equals(field.key()) && sentenceChipTier != null
                    && Math.abs(sentenceChipTier.doubleValue() - number.doubleValue()) <= 1e-9) {
                return false;
            }
        }
        return true;
    }

    private static List<NeedsTemplateMerger.Change> mergeChanges(
            List<ValidChange> valid, NeedsTemplateCatalog catalog, NeedsTemplateResult base) {
        LinkedHashMap<String, List<ValidChange>> grouped = new LinkedHashMap<>();
        for (ValidChange change : valid) {
            grouped.computeIfAbsent(change.field().key(), ignored -> new ArrayList<>()).add(change);
        }
        List<NeedsTemplateMerger.Change> result = new ArrayList<>();
        for (Map.Entry<String, List<ValidChange>> entry : grouped.entrySet()) {
            String key = entry.getKey();
            Field field = catalog.field(key);
            List<ValidChange> fieldChanges = entry.getValue();
            if (BRAND_FIELDS.contains(key)) {
                List<ValidChange> mustChanges = fieldChanges.stream()
                        .filter(change -> "MUST".equals(change.level())).toList();
                List<ValidChange> wantChanges = fieldChanges.stream()
                        .filter(change -> "WANT".equals(change.level())).toList();
                if (!mustChanges.isEmpty()) {
                    result.add(new NeedsTemplateMerger.Change(
                            key, NeedsTemplateMerger.Change.MUST, listValues(mustChanges)));
                    if (!wantChanges.isEmpty()) {
                        result.add(new NeedsTemplateMerger.Change(
                                key, NeedsTemplateMerger.Change.WANT, listValues(wantChanges)));
                    }
                } else if (!wantChanges.isEmpty()) {
                    result.add(new NeedsTemplateMerger.Change(
                            key, NeedsTemplateMerger.Change.WANT, listValues(wantChanges)));
                }
                continue;
            }
            if (isSingleValue(field)) {
                String level = fieldChanges.stream().anyMatch(change -> "MUST".equals(change.level()))
                        ? NeedsTemplateMerger.Change.MUST : fieldChanges.get(fieldChanges.size() - 1).level();
                Object value;
                if (field.type() == NeedsTemplateCatalog.FieldType.ENUM_LIST) {
                    LinkedHashSet<String> values = new LinkedHashSet<>();
                    for (ValidChange change : fieldChanges) {
                        addListValues(values, change.value());
                    }
                    if (OS_FIELD.equals(key)
                            && values.contains(OsChoice.WINDOWS_SELF_INSTALL.name())) {
                        values.add(OsChoice.WINDOWS_PREINSTALLED.name());
                    }
                    value = List.copyOf(values);
                } else {
                    value = fieldChanges.get(fieldChanges.size() - 1).value();
                }
                NeedsTemplateResult.FieldValue baseValue = base.fields().get(key);
                if ("MUST".equals(level) && baseValue != null && baseValue.must() != null
                        && baseValue.must().equals(value)
                        && (CATEGORY_ALWAYS_FIELDS.contains(key) || !anyQuoteHasNumber(fieldChanges))) {
                    continue;
                }
                result.add(new NeedsTemplateMerger.Change(key, level, value));
                continue;
            }
            ValidChange must = null;
            ValidChange want = null;
            ValidChange guess = null;
            for (ValidChange change : fieldChanges) {
                if ("MUST".equals(change.level())) {
                    must = change;
                } else if ("WANT".equals(change.level())) {
                    want = change;
                } else if (NeedsTemplateMerger.Change.GUESS.equals(change.level())) {
                    guess = change;
                }
            }
            if (must != null) {
                result.add(new NeedsTemplateMerger.Change(
                        key, NeedsTemplateMerger.Change.MUST, must.value()));
                if (want != null && NeedsTemplateMerger.isStricter(field, want.value(), must.value())) {
                    result.add(new NeedsTemplateMerger.Change(
                            key, NeedsTemplateMerger.Change.WANT, want.value()));
                }
            } else if (want != null) {
                result.add(new NeedsTemplateMerger.Change(
                        key, NeedsTemplateMerger.Change.WANT, want.value()));
            } else if (guess != null) {
                result.add(new NeedsTemplateMerger.Change(
                        key, NeedsTemplateMerger.Change.GUESS, guess.value()));
            }
        }
        return result;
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
            if (!NeedsTemplateNumbers.parse(change.quote()).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isCategoryNumberEcho(
            Object value, String level, String quote, NeedsTemplateResult.FieldValue base) {
        if (!"MUST".equals(level) || !(value instanceof Number) || base == null
                || !java.util.Objects.equals(base.must(), value)) {
            return false;
        }
        return NeedsTemplateNumbers.parse(quote).isEmpty();
    }

    private static boolean allowsAsTierOne(String quote) {
        String normalized = normalizeForQuote(quote);
        for (String word : AS_TIER_ONE_WORDS) {
            if (normalized.contains(normalizeForQuote(word))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isScreenDirectionMismatch(Field field, String quote) {
        if (!"screenMin".equals(field.key()) && !"screenMax".equals(field.key())) {
            return false;
        }
        if (containsAny(quote, SCREEN_RANGE_WORDS)) {
            return false;
        }
        boolean lower = containsAny(quote, SCREEN_LOWER_WORDS);
        boolean upper = containsAny(quote, SCREEN_UPPER_WORDS);
        if ("screenMax".equals(field.key())) {
            return lower && !upper;
        }
        return upper && !lower;
    }

    private static boolean containsAny(String quote, List<String> words) {
        String normalized = normalizeForQuote(quote);
        for (String word : words) {
            if (normalized.contains(normalizeForQuote(word))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isGuessStricterThanCategory(
            Field field, Object value, NeedsTemplateResult.FieldValue base) {
        if (base == null) {
            return true;
        }
        for (Object baseline : new Object[]{base.must(), base.want()}) {
            if (baseline != null && !NeedsTemplateMerger.isStricter(field, value, baseline)) {
                return false;
            }
        }
        return true;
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
        return field.type() == NeedsTemplateCatalog.FieldType.ENUM
                || field.type() == NeedsTemplateCatalog.FieldType.ENUM_LIST;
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

    private static boolean quoteMatchesNumber(
            Field field, String quote, String sentence, double value) {
        boolean kilograms = WEIGHT_UNIT.equals(field.unit());
        if (containsNumber(quote, value, SCREEN_UNIT.equals(field.unit()), kilograms)) {
            return true;
        }
        if (kilograms
                && WEIGHT_RANGE_WORD.matcher(Normalizer.normalize(quote, Normalizer.Form.NFKC)).find()) {
            for (double number : NeedsTemplateNumbers.parse(quote, kilograms)) {
                if (value >= number && value < number + 1.0) {
                    return true;
                }
            }
        }
        if (!NeedsTemplateNumbers.parse(quote).isEmpty()) {
            return false;
        }
        return NeedsTemplateNumbers.containsNumberWithUnit(
                sentence, value, field.unit(), kilograms);
    }

    private static boolean containsNumber(
            String quote, double value, boolean floorQuoteNumbers, boolean kilograms) {
        for (double number : NeedsTemplateNumbers.parse(quote, kilograms)) {
            double candidate = floorQuoteNumbers ? Math.floor(number) : number;
            if (Math.abs(candidate - value) <= 1e-9) {
                return true;
            }
        }
        return false;
    }

    private static Object parseValue(Field field, String raw) throws InvalidValueException {
        if (raw == null || raw.isBlank()) {
            throw new InvalidValueException("INVALID_VALUE");
        }
        return switch (field.type()) {
            case MIN, MAX -> {
                List<Double> numbers = NeedsTemplateNumbers.parse(raw);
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

    record Validation(
            NeedsTemplateResult result,
            List<NeedsTemplateMerger.Change> changes,
            List<Dropped> dropped,
            List<Downgraded> downgraded
    ) {
    }

    private record ValidChange(Field field, Object value, String level, String quote) {
    }

    private record PendingChange(
            Field field, Object value, Object rawValue, String level, String quote, boolean guessed) {
    }

    private static final class InvalidValueException extends Exception {
        private final String reason;

        private InvalidValueException(String reason) {
            this.reason = reason;
        }
    }
}
