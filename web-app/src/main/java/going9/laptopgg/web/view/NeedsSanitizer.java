package going9.laptopgg.web.view;

import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.recommendation.Purpose;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Drops secondary purposes that duplicate the primary purpose so the UI and server agree. */
public final class NeedsSanitizer {
    private NeedsSanitizer() {
    }

    public static void dropPrimaryFromAlso(NeedsForm form) {
        if (form == null) {
            return;
        }
        Purpose primary = form.effectivePurpose();
        List<String> values = form.getAlso();
        if (values == null || values.isEmpty()) {
            return;
        }
        List<String> filtered = new ArrayList<>();
        for (String raw : values) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            Purpose parsed = parse(raw);
            if (parsed == null || primary == null || parsed != primary) {
                filtered.add(raw);
            }
        }
        form.setAlso(filtered);
    }

    public static NeedsForm copyWithoutPrimary(NeedsForm form) {
        NeedsForm copy = form.copy();
        dropPrimaryFromAlso(copy);
        return copy;
    }

    private static Purpose parse(String raw) {
        try {
            return Purpose.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
