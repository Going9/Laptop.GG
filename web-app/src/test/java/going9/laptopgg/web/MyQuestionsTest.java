package going9.laptopgg.web;

import going9.laptopgg.question.QuestionService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class MyQuestionsTest {
    @Test
    void cookieIsBoundedUntrustedAndPrivate() {
        var service = mock(QuestionService.class);
        var mine = new MyQuestions(service);
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        mine.show(request, response, new ExtendedModelMap());
        verifyNoInteractions(service);
        assertThat(response.getHeader("Cache-Control")).isEqualTo("private, no-cache");
        for (String value : new String[]{"", "bad", "1--2", "0", "-1", "9223372036854775808", "1-2-3-4-5-6"}) {
            assertThat(MyQuestions.parse(value)).isEmpty();
        }
        request.setSecure(true);
        request.setCookies(new Cookie("my_questions", "1-2-3-4-5"));
        mine.update(request, response, 6, false);
        assertThat(response.getHeader("Set-Cookie")).contains("6-1-2-3-4", "HttpOnly", "Secure", "SameSite=Lax", "Path=/", "Max-Age=2592000");
        response = new MockHttpServletResponse();
        mine.update(request, response, 3, true);
        assertThat(response.getHeader("Set-Cookie")).contains("my_questions=1-2-4-5;");
    }
}
