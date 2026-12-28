package going9.laptopgg.web;

import going9.laptopgg.advice.NeedsParseResult;
import going9.laptopgg.advice.NeedsQueryService;
import going9.laptopgg.advice.RecommendationNeeds;
import going9.laptopgg.catalog.LaptopDetailPageData;
import going9.laptopgg.catalog.LaptopDetailService;
import going9.laptopgg.comment.CommentModels;
import going9.laptopgg.comment.CommentService;
import going9.laptopgg.insight.Conditions;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.web.CatalogSeo;
import going9.laptopgg.web.view.ConditionUrls;
import going9.laptopgg.web.view.LaptopDetailPageModel;
import going9.laptopgg.web.view.LaptopDetailPageModelFactory;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.LinkedHashMap;
import java.util.List;

@PageController
public class LaptopPageController {
    private final LaptopDetailService detailService;
    private final CommentService commentService;
    private final LaptopDetailPageModelFactory modelFactory;
    private final InsightRecorder insights;
    private final NeedsQueryService queryService;

    public LaptopPageController(LaptopDetailService detailService, CommentService commentService,
                                LaptopDetailPageModelFactory modelFactory, InsightRecorder insights,
                                NeedsQueryService queryService) {
        this.detailService = detailService;
        this.commentService = commentService;
        this.modelFactory = modelFactory;
        this.insights = insights;
        this.queryService = queryService;
    }

    @GetMapping("/laptops/{laptopId}")
    public String showLaptopDetail(@PathVariable Long laptopId, Model model, HttpServletRequest request) {
        LaptopDetailPageData data = detailService.getPage(laptopId);
        List<CommentModels.CommentResult> comments = commentService.listByLaptop(laptopId);
        RecommendationNeeds validatedConditions = validatedConditions(request);
        LaptopDetailPageModel page = modelFactory.create(laptopId, data, comments, validatedConditions);
        model.addAttribute("laptopPage", page);
        var questionParams = new LinkedHashMap<>(queryService.toQueryParams(validatedConditions));
        questionParams.put("laptops", List.of(String.valueOf(laptopId)));
        model.addAttribute("questionUrl", ConditionUrls.withConditions("/questions/new", questionParams));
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

    private RecommendationNeeds validatedConditions(HttpServletRequest request) {
        if (!queryService.hasConditionParams(request)) {
            return null;
        }
        NeedsParseResult parsed = queryService.parse(request, true);
        return parsed.valid() ? parsed.needs() : null;
    }
}
