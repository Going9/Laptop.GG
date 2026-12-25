package going9.laptopgg.web;

import going9.laptopgg.catalog.ApplicationException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;

import java.util.LinkedHashMap;
import java.util.Map;

@ControllerAdvice(annotations = PageController.class)
@Order(Ordered.LOWEST_PRECEDENCE)
public class PageExceptionHandler {
    @ExceptionHandler(ApplicationException.class)
    public ModelAndView handleApplicationException(ApplicationException exception) {
        return render(WebErrorDescriptor.from(exception));
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class,
            BindException.class
    })
    public ModelAndView handleFrameworkBadRequest() {
        return render(WebErrorDescriptor.badRequest());
    }

    private ModelAndView render(WebErrorDescriptor error) {
        Map<String, Object> model = new LinkedHashMap<>();
        model.put("statusCode", error.status().value());
        model.put("errorTitle", error.title());
        model.put("errorMessage", error.message());
        return new ModelAndView("error/application-error", model, error.status());
    }
}
