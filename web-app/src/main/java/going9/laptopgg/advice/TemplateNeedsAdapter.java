package going9.laptopgg.advice;

import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.ai.NeedsTemplateCatalog.Category;
import going9.laptopgg.ai.NeedsTemplateResult;
import going9.laptopgg.ai.NeedsTemplateResult.FieldValue;
import going9.laptopgg.recommendation.BuyerNeeds;
import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.Constraints;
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

/** Temporary bridge from the template condition model to the current BuyerNeeds until the engine merge lands. */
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
        Carry carry = parseCarry(fieldValue(template, "carry"));
        Set<OsChoice> allowedOs = parseOs(fieldValue(template, "os"));
        boolean license = Boolean.TRUE.equals(fieldValue(template, "license"));
        Priority priority = parsePriority(fieldValue(template, "priority"));
        boolean charger = Boolean.TRUE.equals(fieldValue(template, "charger"));
        Constraints required = new Constraints(
                number(fieldValue(template, "weight", "must")),
                integer(fieldValue(template, "ram", "must")),
                bool(fieldValue(template, "ramUpgrade", "must")),
                integer(fieldValue(template, "storage", "must")),
                integer(fieldValue(template, "screenMin", "must")),
                integer(fieldValue(template, "screenMax", "must")));
        Constraints preferred = new Constraints(
                number(fieldValue(template, "weight", "want")),
                integer(fieldValue(template, "ram", "want")),
                bool(fieldValue(template, "ramUpgrade", "want")),
                integer(fieldValue(template, "storage", "want")),
                integer(fieldValue(template, "screenMin", "want")),
                integer(fieldValue(template, "screenMax", "want")));
        return new BuyerNeeds(
                needs.budgetWon(),
                primary,
                secondary,
                carry,
                allowedOs,
                license,
                priority,
                charger,
                required,
                preferred);
    }

    private static Object fieldValue(NeedsTemplateResult template, String key) {
        FieldValue value = template.fields().get(key);
        if (value == null) {
            return null;
        }
        return value.must() != null ? value.must() : value.want();
    }

    private static Object fieldValue(NeedsTemplateResult template, String key, String level) {
        FieldValue value = template.fields().get(key);
        if (value == null) {
            return null;
        }
        return "must".equals(level) ? value.must() : value.want();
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

    private static Set<OsChoice> parseOs(Object raw) {
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            return EnumSet.allOf(OsChoice.class);
        }
        EnumSet<OsChoice> result = EnumSet.noneOf(OsChoice.class);
        for (Object item : list) {
            try {
                result.add(OsChoice.valueOf(String.valueOf(item).toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                // Ignore values the old engine does not know.
            }
        }
        return result.isEmpty() ? EnumSet.allOf(OsChoice.class) : result;
    }

    private static Double number(Object raw) {
        return raw instanceof Number number ? number.doubleValue() : null;
    }

    private static Integer integer(Object raw) {
        return raw instanceof Number number ? (int) Math.floor(number.doubleValue()) : null;
    }

    private static Boolean bool(Object raw) {
        return raw instanceof Boolean value ? value : null;
    }
}
