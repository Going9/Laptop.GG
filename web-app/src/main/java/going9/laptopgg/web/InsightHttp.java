package going9.laptopgg.web;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Locale;

/** Server-side helpers for insight recording without storing request addresses or user agents. */
public final class InsightHttp {
    private InsightHttp() {
    }

    public static boolean isBot(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        String userAgent = request.getHeader("User-Agent");
        if (userAgent == null || userAgent.isBlank()) {
            return false;
        }
        String normalized = userAgent.toLowerCase(Locale.ROOT);
        return normalized.contains("bot") || normalized.contains("crawl") || normalized.contains("spider");
    }
}
