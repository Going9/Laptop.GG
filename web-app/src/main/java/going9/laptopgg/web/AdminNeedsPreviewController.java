package going9.laptopgg.web;

import going9.laptopgg.ai.NeedsTemplatePreviewResponse;
import going9.laptopgg.ai.NeedsTemplatePreviewService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/laptops")
public class AdminNeedsPreviewController {
    private final NeedsTemplatePreviewService previewService;

    public AdminNeedsPreviewController(NeedsTemplatePreviewService previewService) {
        this.previewService = previewService;
    }

    @PostMapping("/interpret-preview")
    public NeedsTemplatePreviewResponse interpretPreview(@RequestBody PreviewRequest request) {
        if (request == null || request.text() == null || request.text().strip().isEmpty()) {
            throw new IllegalArgumentException("text를 입력해 주세요.");
        }
        return previewService.preview(request.text(), request.instructions(),
                request.includeCurrent() == null || request.includeCurrent());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> invalid(IllegalArgumentException ex) {
        return Map.of("message", ex.getMessage());
    }

    public record PreviewRequest(String text, String instructions, Boolean includeCurrent) {
    }
}
