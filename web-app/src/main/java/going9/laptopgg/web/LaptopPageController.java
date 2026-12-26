package going9.laptopgg.web;

import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.catalog.LaptopDetailPageData;
import going9.laptopgg.catalog.LaptopDetailService;
import going9.laptopgg.comment.CommentService;
import going9.laptopgg.insight.Conditions;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.web.dto.response.CommentResponse;
import going9.laptopgg.web.CatalogSeo;
import going9.laptopgg.web.view.ConditionUrls;
import going9.laptopgg.web.view.LaptopDetailPageModel;
import going9.laptopgg.web.view.LaptopDetailPageModelFactory;
import going9.laptopgg.web.view.NeedsSanitizer;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@PageController
public class LaptopPageController {
    private final LaptopDetailService detailService;
    private final CommentService commentService;
    private final LaptopDetailPageModelFactory modelFactory;
    private final InsightRecorder insights;

    public LaptopPageController(LaptopDetailService detailService, CommentService commentService,
                                LaptopDetailPageModelFactory modelFactory, InsightRecorder insights) {
        this.detailService = detailService;
        this.commentService = commentService;
        this.modelFactory = modelFactory;
        this.insights = insights;
    }

    @GetMapping("/laptops/{laptopId}")
    public String showLaptopDetail(@PathVariable Long laptopId,
                                   @ModelAttribute("detailConditions") NeedsForm detailConditions,
                                   Model model, HttpServletRequest request) {
        LaptopDetailPageData data = detailService.getPage(laptopId);
        List<CommentResponse> comments = commentService.listByLaptop(laptopId).stream()
                .map(CommentResponse::from)
                .toList();
        NeedsForm validatedConditions = validatedConditions(detailConditions, request);
        LaptopDetailPageModel page = modelFactory.create(laptopId, data, comments, validatedConditions);
        model.addAttribute("laptopPage", page);
        model.addAttribute("seo", CatalogSeo.product(page.laptopDetail()));
        if (!InsightHttp.isBot(request)) {
            try {
                insights.record(InsightEvent.DETAIL_VIEW, "detail", laptopId, Conditions.none());
            } catch (RuntimeException ignored) {
                // Detail rendering must not depend on analytics storage.
            }
        }
        return "laptop-detail";
    }

    private static NeedsForm validatedConditions(NeedsForm form, HttpServletRequest request) {
        boolean hasConditionParam = request.getParameterMap().keySet().stream()
                .anyMatch(ConditionUrls.ALL_CONDITION_KEYS::contains);
        if (!hasConditionParam) {
            return null;
        }
        NeedsSanitizer.dropPrimaryFromAlso(form);
        if (!form.validate().isEmpty()) {
            return null;
        }
        return form;
    }
}
