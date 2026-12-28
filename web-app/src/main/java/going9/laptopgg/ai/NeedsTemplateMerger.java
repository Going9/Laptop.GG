package going9.laptopgg.ai;

import going9.laptopgg.ai.NeedsTemplateCatalog.Category;
import going9.laptopgg.ai.NeedsTemplateCatalog.Field;
import going9.laptopgg.ai.NeedsTemplateCatalog.FieldType;
import going9.laptopgg.recommendation.OsChoice;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class NeedsTemplateMerger {
    private static final String OS_FIELD = "os";
    private static final java.util.Set<String> BRAND_FIELDS = java.util.Set.of("brandInclude", "brandExclude");

    private NeedsTemplateMerger() {
    }

    public record Change(String field, String level, Object value) {
        public static final String MUST = "MUST";
        public static final String WANT = "WANT";
        public static final String GUESS = "GUESS";
        public static final String OFF = "OFF";
    }

    public static NeedsTemplateResult merge(
            NeedsTemplateCatalog catalog, String category, List<String> also, List<Change> changes) {
        LinkedHashMap<String, MutableField> fields = new LinkedHashMap<>();
        for (Field field : catalog.fields()) {
            fields.put(field.key(), new MutableField());
        }
        List<String> effectiveAlso = effectiveAlso(catalog, category, also);
        String asWeight = null;
        if (category != null && catalog.category(category) != null) {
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
            if (!effectiveAlso.isEmpty()) {
                for (String alsoId : effectiveAlso) {
                    Category additional = catalog.category(alsoId);
                    if (additional == null) {
                        continue;
                    }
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
        }
        applyChanges(changes, fields, catalog);
        LinkedHashMap<String, NeedsTemplateResult.FieldValue> completed = new LinkedHashMap<>();
        for (Map.Entry<String, MutableField> entry : fields.entrySet()) {
            MutableField value = entry.getValue();
            completed.put(entry.getKey(), new NeedsTemplateResult.FieldValue(value.must, value.want, value.source));
        }
        return new NeedsTemplateResult(
                Collections.unmodifiableMap(completed),
                category,
                effectiveAlso,
                null,
                List.of(),
                asWeight);
    }

    public static boolean samePurpose(NeedsTemplateCatalog catalog, String category, String alsoId) {
        if (category == null || alsoId == null) {
            return false;
        }
        Category primary = catalog.category(category);
        Category extra = catalog.category(alsoId);
        return primary != null && extra != null && primary.purpose() != null
                && primary.purpose().equals(extra.purpose());
    }

    public static List<String> effectiveAlso(
            NeedsTemplateCatalog catalog, String category, List<String> also) {
        if (also == null || also.isEmpty()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (String alsoId : also) {
            if (alsoId == null || alsoId.isBlank() || alsoId.equals(category)
                    || samePurpose(catalog, category, alsoId) || result.contains(alsoId)) {
                continue;
            }
            result.add(alsoId);
        }
        return List.copyOf(result);
    }

    private static void applyChanges(
            List<Change> changes, LinkedHashMap<String, MutableField> fields, NeedsTemplateCatalog catalog) {
        if (changes == null) {
            return;
        }
        LinkedHashMap<String, List<Change>> grouped = new LinkedHashMap<>();
        for (Change change : changes) {
            if (change == null || change.field() == null || catalog.field(change.field()) == null) {
                continue;
            }
            grouped.computeIfAbsent(change.field(), ignored -> new ArrayList<>()).add(change);
        }
        for (Map.Entry<String, List<Change>> entry : grouped.entrySet()) {
            Field field = catalog.field(entry.getKey());
            MutableField target = fields.get(entry.getKey());
            List<Change> fieldChanges = entry.getValue();
            boolean off = fieldChanges.stream().anyMatch(change -> Change.OFF.equals(change.level()));
            if (off) {
                target.must = null;
                target.want = null;
                target.source = null;
                continue;
            }
            if (BRAND_FIELDS.contains(field.key())) {
                applyBrandChanges(target, fieldChanges);
                continue;
            }
            if (field.type() == FieldType.ENUM || field.type() == FieldType.ENUM_LIST) {
                applySingleValue(field, target, fieldChanges);
                continue;
            }
            applyMultiLevel(field, target, fieldChanges);
        }
    }

    private static void applyBrandChanges(MutableField target, List<Change> fieldChanges) {
        List<Change> valued = fieldChanges.stream().filter(change -> change.value() != null).toList();
        boolean cleared = fieldChanges.stream().anyMatch(change -> change.value() == null);
        if (valued.isEmpty()) {
            if (cleared) {
                target.must = null;
                target.want = null;
                target.source = null;
            }
            return;
        }
        List<Change> mustChanges = valued.stream()
                .filter(change -> Change.MUST.equals(change.level())).toList();
        List<Change> wantChanges = valued.stream()
                .filter(change -> Change.WANT.equals(change.level())).toList();
        if (!mustChanges.isEmpty()) {
            target.must = listValues(mustChanges);
            target.want = wantChanges.isEmpty() ? null : listValues(wantChanges);
            target.source = Source.USER_MUST.name();
        } else if (!wantChanges.isEmpty()) {
            target.want = listValues(wantChanges);
            target.source = Source.USER_WANT.name();
        } else {
            target.want = listValues(valued.stream()
                    .filter(change -> Change.GUESS.equals(change.level())).toList());
            target.source = Source.CATEGORY.name();
        }
    }

    private static List<String> listValues(List<Change> changes) {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        for (Change change : changes) {
            if (change.value() instanceof List<?> list) {
                for (Object item : list) {
                    values.add(String.valueOf(item));
                }
            } else {
                values.add(String.valueOf(change.value()));
            }
        }
        return List.copyOf(values);
    }

    private static void applySingleValue(Field field, MutableField target, List<Change> fieldChanges) {
        List<Change> valued = fieldChanges.stream()
                .filter(change -> change.value() != null)
                .toList();
        boolean cleared = fieldChanges.stream().anyMatch(change -> change.value() == null);
        if (valued.isEmpty()) {
            if (cleared) {
                target.must = null;
                target.want = null;
                target.source = null;
            }
            return;
        }
        String level = valued.stream().anyMatch(change -> Change.MUST.equals(change.level()))
                ? Change.MUST
                : valued.stream().anyMatch(change -> Change.WANT.equals(change.level()))
                        ? Change.WANT : valued.get(valued.size() - 1).level();
        Object value;
        if (field.type() == FieldType.ENUM_LIST) {
            LinkedHashSet<String> values = new LinkedHashSet<>();
            for (Change change : valued) {
                if (change.value() instanceof List<?> list) {
                    for (Object item : list) {
                        values.add(String.valueOf(item));
                    }
                } else {
                    values.add(String.valueOf(change.value()));
                }
            }
            if (OS_FIELD.equals(field.key())
                    && values.contains(OsChoice.WINDOWS_SELF_INSTALL.name())) {
                values.add(OsChoice.WINDOWS_PREINSTALLED.name());
            }
            value = List.copyOf(values);
        } else {
            value = valued.get(valued.size() - 1).value();
        }
        if (Change.GUESS.equals(level)) {
            target.want = value;
            target.source = Source.CATEGORY.name();
            return;
        }
        target.must = value;
        target.want = null;
        target.source = Change.MUST.equals(level) ? Source.USER_MUST.name() : Source.USER_WANT.name();
    }

    private static void applyMultiLevel(Field field, MutableField target, List<Change> fieldChanges) {
        boolean mustTouched = false;
        boolean wantTouched = false;
        boolean guessTouched = false;
        Change must = null;
        Change want = null;
        Change guess = null;
        for (Change change : fieldChanges) {
            if (Change.MUST.equals(change.level())) {
                must = change;
                mustTouched = true;
            } else if (Change.WANT.equals(change.level())) {
                want = change;
                wantTouched = true;
            } else if (Change.GUESS.equals(change.level())) {
                guess = change;
                guessTouched = true;
            }
        }
        if (mustTouched && must.value() != null) {
            target.must = must.value();
            Object wantValue = want == null ? null : want.value();
            target.want = wantValue != null && isStricter(field, wantValue, must.value())
                    ? wantValue : null;
            target.source = Source.USER_MUST.name();
            return;
        }
        if (mustTouched) {
            target.must = null;
        }
        if (wantTouched) {
            target.want = want.value();
        }
        if (!mustTouched && !wantTouched && guessTouched && guess.value() != null) {
            target.want = guess.value();
            target.source = Source.CATEGORY.name();
            return;
        }
        if (must != null || want != null) {
            if (target.must == null && target.want == null) {
                target.source = null;
            } else if (mustTouched) {
                target.source = Source.USER_MUST.name();
            } else {
                target.source = Source.USER_WANT.name();
            }
        }
    }

    static boolean isStricter(Field field, Object candidate, Object reference) {
        if (candidate == null || reference == null || Objects.equals(candidate, reference)) {
            return false;
        }
        if (!(candidate instanceof Number candidateNumber)
                || !(reference instanceof Number referenceNumber)) {
            return false;
        }
        return switch (field.type()) {
            case MIN -> candidateNumber.doubleValue() > referenceNumber.doubleValue();
            case MAX -> candidateNumber.doubleValue() < referenceNumber.doubleValue();
            default -> false;
        };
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
}
