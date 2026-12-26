package going9.laptopgg.web;

import going9.laptopgg.catalog.ApplicationInvalidStateException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.ModelAndView;

import static org.assertj.core.api.Assertions.assertThat;

class WebExceptionHandlerTest {
    private final ApiExceptionHandler apiHandler = new ApiExceptionHandler();
    private final PageExceptionHandler pageHandler = new PageExceptionHandler();
    private final PageErrorViewResolver errorViewResolver = new PageErrorViewResolver();

    @Test
    void webApiMapsInvalidApplicationStateTo500Response() {
        ResponseEntity<WebErrorResponse> entity = apiHandler.handleApplicationException(
                new ApplicationInvalidStateException("invalid projection"));

        assertThat(entity.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(entity.getBody()).isEqualTo(
                new WebErrorResponse("internal_error", "잠시 뒤 다시 시도해 주세요."));
    }

    @Test
    void webApiMapsMalformedFrameworkRequestsTo400Response() {
        ResponseEntity<WebErrorResponse> entity = apiHandler.handleFrameworkBadRequest();

        assertThat(entity.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(entity.getBody()).isEqualTo(
                new WebErrorResponse("bad_request", "입력값을 다시 확인한 뒤 시도해 주세요."));
    }

    @Test
    void missingPageUsesApplicationErrorViewWithSafe404Copy() {
        ModelAndView modelAndView = errorViewResolver.resolveErrorView(
                new MockHttpServletRequest("GET", "/nope"), HttpStatus.NOT_FOUND, java.util.Map.of());

        assertThat(modelAndView.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(modelAndView.getViewName()).isEqualTo("error/application-error");
        assertThat(modelAndView.getModel()).containsEntry("statusCode", 404)
                .containsEntry("errorTitle", "요청한 정보를 찾을 수 없어요")
                .containsEntry("errorMessage", "대상이 삭제되었거나 주소가 바뀌었을 수 있어요.");
    }

    @Test
    void serverErrorUsesApplicationErrorViewWithoutExceptionDetails() {
        ModelAndView modelAndView = errorViewResolver.resolveErrorView(
                new MockHttpServletRequest("GET", "/boom"), HttpStatus.INTERNAL_SERVER_ERROR,
                java.util.Map.of("exception", "java.lang.IllegalStateException: secret detail",
                        "message", "secret detail"));

        assertThat(modelAndView.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(modelAndView.getViewName()).isEqualTo("error/application-error");
        assertThat(modelAndView.getModel()).containsEntry("statusCode", 500)
                .containsEntry("errorTitle", "일시적인 문제가 생겼어요")
                .containsEntry("errorMessage", "잠시 뒤 다시 시도해 주세요.")
                .doesNotContainValue("secret detail");
    }

    @Test
    void webPageMapsInvalidApplicationStateToHtmlErrorPage() {
        ModelAndView modelAndView = pageHandler.handleApplicationException(
                new ApplicationInvalidStateException("invalid projection"));

        assertThat(modelAndView.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(modelAndView.getViewName()).isEqualTo("error/application-error");
        assertThat(modelAndView.getModel()).containsEntry("statusCode", 500);
        assertThat(modelAndView.getModel()).containsEntry("errorTitle", "일시적인 문제가 생겼어요");
        assertThat(modelAndView.getModel()).containsEntry("errorMessage", "잠시 뒤 다시 시도해 주세요.");
    }
}
