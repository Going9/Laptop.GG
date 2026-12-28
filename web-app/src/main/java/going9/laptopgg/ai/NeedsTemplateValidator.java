package going9.laptopgg.ai;

import going9.laptopgg.ai.NeedsTemplateCatalog.Field;
import going9.laptopgg.ai.NeedsTemplatePreviewResponse.Downgraded;
import going9.laptopgg.ai.NeedsTemplatePreviewResponse.Dropped;
import going9.laptopgg.recommendation.Chips;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

final class NeedsTemplateValidator {
    private static final String SCREEN_UNIT = "형";
    private static final String WEIGHT_UNIT = "kg";
    private static final String GPU_TIER_FIELD = "gpuTier";
    private static final Pattern WEIGHT_RANGE_WORD = Pattern.compile("초반|중반|후반|대");

    private NeedsTemplateValidator() {
    }

    static Validation validate(String text, NeedsTemplateDraft draft, NeedsTemplateCatalog catalog) {
        String normalizedSentence = normalizeForQuote(text);
        List<Dropped> dropped = new ArrayList<>();
        List<Downgraded> downgraded = new ArrayList<>();

        String category = category(draft.category(), dropped, catalog);
        List<String> also = alsoCategories(draft.also(), category, dropped, catalog);
        Integer budget = budget(draft.budget(), normalizedSentence, dropped, downgraded);
        List<NeedsTemplateMerger.Change> changes = changes(
                draft.changes(), normalizedSentence, dropped, downgraded, catalog);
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
        if (!containsNumber(draft.quote(), draft.value().doubleValue(), false)) {
            downgraded.add(new Downgraded("budget", draft.value(), draft.quote(), "QUOTE_NUMBER_MISSING"));
        }
        return draft.value();
    }

    private static List<NeedsTemplateMerger.Change> changes(
            List<NeedsTemplateDraft.ChangeDraft> raw,
            String normalizedSentence,
            List<Dropped> dropped,
            List<Downgraded> downgraded,
            NeedsTemplateCatalog catalog) {
        List<NeedsTemplateMerger.Change> result = new ArrayList<>();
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
            String quoteError = quoteError(change.quote(), normalizedSentence);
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
                    value = catalog.parseValue(field.key(), change.value());
                } catch (IllegalArgumentException ex) {
                    String reason = "OUT_OF_RANGE".equals(ex.getMessage()) ? "OUT_OF_RANGE" : "INVALID_VALUE";
                    dropped.add(new Dropped(field.key(), change.value(), change.quote(), reason));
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
            result.add(new NeedsTemplateMerger.Change(field.key(), level, value));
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

    private static String quoteError(String quote, String normalizedSentence) {
        if (quote == null || quote.isBlank()) {
            return "QUOTE_MISSING";
        }
        String normalizedQuote = normalizeForQuote(quote);
        if (normalizedQuote.length() < 2) {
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
        if (containsNumber(quote, value, SCREEN_UNIT.equals(field.unit()))) {
            return true;
        }
        if (!WEIGHT_UNIT.equals(field.unit())
                || !WEIGHT_RANGE_WORD.matcher(Normalizer.normalize(quote, Normalizer.Form.NFKC)).find()) {
            return false;
        }
        for (double number : NeedsTemplateNumbers.parse(quote)) {
            if (value >= number && value < number + 1.0) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsNumber(String quote, double value, boolean floorQuoteNumbers) {
        for (double number : NeedsTemplateNumbers.parse(quote)) {
            double candidate = floorQuoteNumbers ? Math.floor(number) : number;
            if (Math.abs(candidate - value) <= 1e-9) {
                return true;
            }
        }
        return false;
    }

    record Validation(
            NeedsTemplateResult result,
            List<NeedsTemplateMerger.Change> changes,
            List<Dropped> dropped,
            List<Downgraded> downgraded
    ) {
    }
}
