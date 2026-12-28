package going9.laptopgg.advice;

import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.ai.NeedsTemplateCatalog.Category;
import going9.laptopgg.ai.NeedsTemplateResult;
import going9.laptopgg.ai.NeedsTemplateResult.FieldValue;
import going9.laptopgg.recommendation.AsWeight;
import going9.laptopgg.recommendation.BuyerNeeds;
import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.Condition;
import going9.laptopgg.recommendation.Conditions;
import going9.laptopgg.recommendation.Manufacturer;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Priority;
import going9.laptopgg.recommendation.Purpose;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Maps the completed template condition model to the recommendation engine BuyerNeeds. */
@Service
public class TemplateNeedsAdapter {
    private final NeedsTemplateCatalog catalog;

    public TemplateNeedsAdapter(NeedsTemplateCatalog catalog) {
        this.catalog = catalog;
    }

    public BuyerNeeds toBuyerNeeds(RecommendationNeeds needs) {
        if (needs == null || needs.category() == null) {
            throw new NeedsValidationException(List.of("쓰는 일을 골라 주세요."));
        }
        Category category = catalog.category(needs.category());
        if (category == null) {
            throw new NeedsValidationException(List.of("쓰는 일을 확인해 주세요: " + needs.category()));
        }
        if (needs.budgetWon() == null || needs.budgetWon() <= 0) {
            throw new NeedsValidationException(List.of("예산을 입력해 주세요."));
        }
        NeedsTemplateResult template = needs.completedTemplate(catalog);
        Purpose primary = parsePurpose(category.extras().get("purpose"), Purpose.DOCUMENT);
        Set<Purpose> secondary = new LinkedHashSet<>();
        for (String alsoId : needs.also()) {
            Category extra = catalog.category(alsoId);
            if (extra == null) {
                continue;
            }
            Purpose purpose = parsePurpose(extra.extras().get("purpose"), null);
            if (purpose != null && purpose != primary) {
                secondary.add(purpose);
            }
        }
        Conditions.Builder required = Conditions.builder();
        Conditions.Builder preferred = Conditions.builder();
        Conditions.Builder categoryPreferred = Conditions.builder();
        for (Condition condition : Condition.values()) {
            FieldValue value = template.fields().get(condition.key());
            if (value == null) {
                continue;
            }
            if (value.must() != null) {
                boolean brandWant = "USER_WANT".equals(value.source())
                        && (condition == Condition.BRAND_INCLUDE || condition == Condition.BRAND_EXCLUDE);
                put(brandWant ? preferred : required, condition, value.must());
            }
            if (value.want() != null) {
                boolean userWant = "USER_WANT".equals(value.source()) || "USER_MUST".equals(value.source());
                put(userWant ? preferred : categoryPreferred, condition, value.want());
            }
        }
        return new BuyerNeeds(
                needs.budgetWon(),
                primary,
                secondary,
                parseCarry(fieldValue(template, "carry")),
                parseOs(fieldValue(template, "os")),
                Boolean.TRUE.equals(fieldValue(template, "license")),
                parsePriority(fieldValue(template, "priority")),
                Boolean.TRUE.equals(fieldValue(template, "charger")),
                required.build(),
                preferred.build(),
                categoryPreferred.build(),
                parseAsWeight(template.asWeight()));
    }

    private static void put(Conditions.Builder builder, Condition condition, Object raw) {
        Object value = conditionValue(condition, raw);
        if (value != null) {
            builder.put(condition, value);
        }
    }

    private static Object conditionValue(Condition condition, Object raw) {
        if (raw == null) {
            return null;
        }
        if (condition == Condition.BRAND_INCLUDE || condition == Condition.BRAND_EXCLUDE) {
            List<Manufacturer> result = new ArrayList<>();
            if (raw instanceof List<?> list) {
                for (Object item : list) {
                    addManufacturer(result, item);
                }
            } else {
                addManufacturer(result, raw);
            }
            return result.isEmpty() ? null : List.copyOf(result);
        }
        if (condition.kind() == Condition.ValueKind.BOOLEAN) {
            return raw instanceof Boolean bool ? bool : Boolean.valueOf(String.valueOf(raw));
        }
        if (raw instanceof Number number) {
            return number;
        }
        String text = String.valueOf(raw).trim();
        try {
            return text.contains(".") ? (Object) Double.valueOf(text) : (Object) Long.valueOf(text);
        } catch (NumberFormatException ex) {
            return raw;
        }
    }

    private static void addManufacturer(List<Manufacturer> target, Object raw) {
        if (raw instanceof Manufacturer manufacturer) {
            target.add(manufacturer);
            return;
        }
        Manufacturer.fromText(String.valueOf(raw)).ifPresent(target::add);
    }

    private static Object fieldValue(NeedsTemplateResult template, String key) {
        FieldValue value = template.fields().get(key);
        if (value == null) {
            return null;
        }
        return value.must() != null ? value.must() : value.want();
    }

    private static Purpose parsePurpose(Object raw, Purpose fallback) {
        if (raw == null) {
            return fallback;
        }
        try {
            return Purpose.valueOf(String.valueOf(raw).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    private static Carry parseCarry(Object raw) {
        if (raw == null) {
            return Carry.SOMETIMES;
        }
        try {
            return Carry.valueOf(String.valueOf(raw).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return Carry.SOMETIMES;
        }
    }

    private static Priority parsePriority(Object raw) {
        if (raw == null) {
            return Priority.BALANCED;
        }
        try {
            return Priority.valueOf(String.valueOf(raw).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return Priority.BALANCED;
        }
    }

    private static AsWeight parseAsWeight(Object raw) {
        if (raw == null) {
            return AsWeight.LOW;
        }
        try {
            return AsWeight.valueOf(String.valueOf(raw).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return AsWeight.LOW;
        }
    }

    private static Set<OsChoice> parseOs(Object raw) {
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            return EnumSet.allOf(OsChoice.class);
        }
        EnumSet<OsChoice> result = EnumSet.noneOf(OsChoice.class);
        for (Object item : list) {
            try {
                result.add(OsChoice.valueOf(String.valueOf(item).toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                // Ignore unknown OS strings.
            }
        }
        return result.isEmpty() ? EnumSet.allOf(OsChoice.class) : result;
    }
}
