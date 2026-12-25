package going9.laptopgg.web;

import going9.laptopgg.insight.DemandAnalyzer;
import going9.laptopgg.insight.DemandReport;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/laptops/insight")
public class InsightAdminApi {
    private final DemandAnalyzer analyzer;

    public InsightAdminApi(DemandAnalyzer analyzer) {
        this.analyzer = analyzer;
    }

    @GetMapping("/demand")
    public DemandReport demand(@RequestParam(defaultValue = "14") int days) {
        if (days < DemandAnalyzer.MIN_DAYS || days > DemandAnalyzer.MAX_DAYS) {
            throw new IllegalArgumentException("days must be between 1 and 180");
        }
        return analyzer.report(days);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> invalid(IllegalArgumentException ex) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("message", ex.getMessage());
        return body;
    }
}
