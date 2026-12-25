package going9.laptopgg.recommendation;

import java.util.Locale;
import java.util.Set;

enum OsKind {
    MACOS,
    WINDOWS,
    NONE,
    UNKNOWN;

    static OsKind parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return UNKNOWN;
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        String compact = lower.replaceAll("\\s+", "");
        if (compact.startsWith("macos")) {
            return MACOS;
        }
        if (compact.contains("freedos") || compact.contains("프리도스")
                || compact.contains("미포함") || compact.contains("리눅스")
                || compact.contains("linux")) {
            return NONE;
        }
        if (compact.contains("윈도우") || compact.contains("windows")) {
            return WINDOWS;
        }
        return UNKNOWN;
    }

    static boolean accepts(OsKind os, Set<OsChoice> allowed) {
        return switch (os) {
            case MACOS -> allowed.contains(OsChoice.MACOS);
            case WINDOWS -> allowed.contains(OsChoice.WINDOWS_PREINSTALLED);
            case NONE -> allowed.contains(OsChoice.WINDOWS_SELF_INSTALL);
            case UNKNOWN -> false;
        };
    }

    boolean included() {
        return this == WINDOWS || this == MACOS;
    }
}
