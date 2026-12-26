package going9.laptopgg.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.webmvc.autoconfigure.error.ErrorViewResolver;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.ModelAndView;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class PageErrorViewResolver implements ErrorViewResolver, Ordered {
    @Override
    public ModelAndView resolveErrorView(HttpServletRequest request, HttpStatus status, Map<String, Object> model) {
        if (status == null) return null;
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("statusCode", status.value());
        if (status == HttpStatus.NOT_FOUND) {
            attributes.put("errorTitle", "요청한 정보를 찾을 수 없어요");
            attributes.put("errorMessage", "대상이 삭제되었거나 주소가 바뀌었을 수 있어요.");
        } else if (status.is5xxServerError()) {
            attributes.put("errorTitle", "일시적인 문제가 생겼어요");
            attributes.put("errorMessage", "잠시 뒤 다시 시도해 주세요.");
        } else if (status == HttpStatus.FORBIDDEN) {
            attributes.put("errorTitle", "요청을 처리할 수 없어요");
            attributes.put("errorMessage", "요청 권한을 확인해 주세요.");
        } else {
            attributes.put("errorTitle", "요청 내용을 확인해 주세요");
            attributes.put("errorMessage", "입력값을 다시 확인한 뒤 시도해 주세요.");
        }
        ModelAndView view = new ModelAndView("error/application-error", attributes);
        view.setStatus(status);
        return view;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
