package going9.laptopgg.web;

import going9.laptopgg.question.QuestionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Component
public class MyQuestions {
    private final QuestionService questions;

    public MyQuestions(QuestionService questions) {
        this.questions = questions;
    }

    public List<Long> read(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return List.of();
        }
        return Arrays.stream(request.getCookies())
                .filter(cookie -> cookie.getName().equals("my_questions"))
                .findFirst()
                .map(cookie -> parse(cookie.getValue()))
                .orElse(List.of());
    }

    static List<Long> parse(String value) {
        if (value == null || !value.matches("[1-9][0-9]{0,18}(?:-[1-9][0-9]{0,18}){0,4}")) {
            return List.of();
        }
        try {
            return Arrays.stream(value.split("-")).map(Long::valueOf).distinct().toList();
        } catch (NumberFormatException ex) {
            return List.of();
        }
    }

    public void show(HttpServletRequest request, HttpServletResponse response, Model model) {
        response.setHeader("Cache-Control", "private, no-cache");
        var ids = read(request);
        model.addAttribute("myQuestions", ids.isEmpty() ? List.of() : questions.recent(ids));
    }

    public void update(HttpServletRequest request, HttpServletResponse response, long id, boolean remove) {
        List<Long> ids = Stream.concat(remove ? Stream.empty() : Stream.of(id), read(request).stream())
                .filter(value -> !remove || value != id)
                .distinct()
                .limit(5)
                .toList();
        response.addHeader("Set-Cookie", ResponseCookie.from("my_questions",
                        ids.stream().map(String::valueOf).collect(Collectors.joining("-")))
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .path("/")
                .maxAge(ids.isEmpty() ? Duration.ZERO : Duration.ofDays(30))
                .build()
                .toString());
    }
}
