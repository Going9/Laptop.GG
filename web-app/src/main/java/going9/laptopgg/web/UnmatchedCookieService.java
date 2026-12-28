package going9.laptopgg.web;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Component
public class UnmatchedCookieService {
    static final String COOKIE_NAME = "needs_unmatched";
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final Duration TTL = Duration.ofMinutes(10);

    public void write(HttpServletResponse response, List<String> unmatched) {
        if (response == null || unmatched == null || unmatched.isEmpty()) {
            return;
        }
        try {
            String json = MAPPER.writeValueAsString(unmatched);
            String value = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(json.getBytes(StandardCharsets.UTF_8));
            ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, value)
                    .path("/recommends")
                    .httpOnly(true)
                    .sameSite("Lax")
                    .maxAge(TTL)
                    .build();
            response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        } catch (RuntimeException ignored) {
            // A cookie failure must not block the result redirect.
        }
    }

    public List<String> readAndClear(HttpServletRequest request, HttpServletResponse response) {
        if (request == null) {
            return List.of();
        }
        String raw = null;
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (COOKIE_NAME.equals(cookie.getName())) {
                    raw = cookie.getValue();
                    break;
                }
            }
        }
        if (raw == null) {
            return List.of();
        }
        if (response != null) {
            clear(response);
        }
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(raw);
            String json = new String(decoded, StandardCharsets.UTF_8);
            String[] values = MAPPER.readValue(json, String[].class);
            if (values == null) {
                return List.of();
            }
            List<String> result = new ArrayList<>();
            for (String value : values) {
                if (value != null && !value.isBlank()) {
                    result.add(value);
                }
            }
            return List.copyOf(result);
        } catch (RuntimeException ex) {
            return List.of();
        }
    }

    private static void clear(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, "")
                .path("/recommends")
                .httpOnly(true)
                .sameSite("Lax")
                .maxAge(Duration.ZERO)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
