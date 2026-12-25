package going9.laptopgg.web;

import going9.laptopgg.catalog.ApplicationException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(annotations = RestController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiExceptionHandler {
    @ExceptionHandler(ApplicationException.class)
    public ResponseEntity<WebErrorResponse> handleApplicationException(ApplicationException exception) {
        return render(WebErrorDescriptor.from(exception));
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class,
            BindException.class
    })
    public ResponseEntity<WebErrorResponse> handleFrameworkBadRequest() {
        return render(WebErrorDescriptor.badRequest());
    }

    private ResponseEntity<WebErrorResponse> render(WebErrorDescriptor error) {
        return ResponseEntity
                .status(error.status())
                .body(new WebErrorResponse(error.code(), error.message()));
    }
}
