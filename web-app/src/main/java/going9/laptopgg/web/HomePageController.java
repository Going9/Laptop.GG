package going9.laptopgg.web;

import going9.laptopgg.advice.CategoryPriceService;
import going9.laptopgg.advice.NeedsQueryService;
import going9.laptopgg.advice.RecommendationNeeds;
import going9.laptopgg.ai.InterpretedNeeds;
import going9.laptopgg.ai.NeedsInterpreter;
import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.insight.Conditions;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.web.view.HomeRecentItem;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@PageController
public class HomePageController {
    public record HomeCategoryItem(String id, String name, Integer startPrice) {
        public String getStartPriceLabel() {
            return startPrice == null ? null : (startPrice / 10_000) + "만원부터";
        }
    }

    private final PublicCatalog catalog;
    private final NeedsInterpreter interpreter;
    private final InsightRecorder insights;
    private final NeedsTemplateCatalog templateCatalog;
    private final CategoryPriceService categoryPriceService;
    private final NeedsQueryService queryService;
    private final UnmatchedCookieService unmatchedCookieService;
    private final MyQuestions mine;

    public HomePageController(PublicCatalog catalog, NeedsInterpreter interpreter,
                              InsightRecorder insights, NeedsTemplateCatalog templateCatalog,
                              CategoryPriceService categoryPriceService, NeedsQueryService queryService,
                              UnmatchedCookieService unmatchedCookieService, MyQuestions mine) {
        this.catalog = catalog;
        this.interpreter = interpreter;
        this.insights = insights;
        this.templateCatalog = templateCatalog;
        this.categoryPriceService = categoryPriceService;
        this.queryService = queryService;
        this.unmatchedCookieService = unmatchedCookieService;
        this.mine = mine;
    }

    @GetMapping("/")
    public String home(Model model, HttpServletRequest request, HttpServletResponse response) {
        mine.show(request, response, model);
        model.addAllAttributes(homeModel("", null));
        return "home";
    }

    @PostMapping("/recommends/interpret")
    public ModelAndView interpret(
            @RequestParam(name = "text", required = false) String text,
            HttpServletRequest request,
            HttpServletResponse response) {
        String fetchSite = request.getHeader("Sec-Fetch-Site");
        if (fetchSite != null && "cross-site".equalsIgnoreCase(fetchSite.trim())) {
            return forbidden();
        }
        String raw = text == null ? "" : text;
        if (raw.strip().isEmpty()) {
            return badRequestHome(raw, "어떤 노트북이 필요한지 적어 주세요.", request, response);
        }
        if (raw.length() > 500) {
            return badRequestHome(raw, "500자까지 적을 수 있어요.", request, response);
        }
        InterpretedNeeds interpreted;
        try {
            interpreted = interpreter.interpret(raw, ClientKeys.of(request));
        } catch (RuntimeException ex) {
            interpreted = InterpretedNeeds.failed();
        }
        if (!InsightHttp.isBot(request)) {
            recordInterpret(interpreted);
        }
        if (!interpreted.succeeded()) {
            return redirect(UriComponentsBuilder.fromPath("/recommends/ask").queryParam("failed", "interpret"));
        }
        unmatchedCookieService.write(response, interpreted.unmatched());
        RecommendationNeeds needs = new RecommendationNeeds(
                interpreted.category(), interpreted.also(), interpreted.budgetWon(), interpreted.changes());
        String path = interpreted.complete() ? "/recommends/result" : "/recommends/ask";
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath(path);
        queryService.toQueryParams(needs).forEach((key, values) ->
                values.forEach(value -> builder.queryParam(key, value)));
        return redirect(builder);
    }

    private Map<String, Object> homeModel(String interpretText, String interpretError) {
        List<PublicCatalog.PublishedLaptop> rows = catalog.publishedForDirectory();
        List<HomeRecentItem> recent = catalog.affordableEligible(rows, 4).stream()
                .map(HomeRecentItem::from)
                .toList();
        Map<String, Integer> prices = categoryPriceService.pricesUsingOffers(
                rows.stream().map(PublicCatalog.PublishedLaptop::offer).toList());
        List<HomeCategoryItem> categories = templateCatalog.categories().stream()
                .map(category -> new HomeCategoryItem(
                        category.id(), category.name(), prices.get(category.id())))
                .toList();
        Map<String, Object> model = new LinkedHashMap<>();
        model.put("recent", recent);
        model.put("categories", categories);
        model.put("interpretText", interpretText == null ? "" : interpretText);
        model.put("interpretError", interpretError);
        model.put("seo", new CatalogSeo(
                "Laptop.GG · 나에게 맞는 노트북 추천",
                "하는 일과 예산을 적으면 맞는 노트북과 감수할 점을 알려 드려요.",
                CatalogSeo.SITE_ORIGIN + "/"));
        return model;
    }

    private ModelAndView badRequestHome(String text, String message,
                                        HttpServletRequest request, HttpServletResponse response) {
        ExtendedModelMap model = new ExtendedModelMap();
        model.addAllAttributes(homeModel(text, message));
        mine.show(request, response, model);
        ModelAndView mav = new ModelAndView("home", model);
        mav.setStatus(HttpStatus.BAD_REQUEST);
        return mav;
    }

    private ModelAndView forbidden() {
        Map<String, Object> model = new LinkedHashMap<>();
        model.put("statusCode", 403);
        model.put("errorTitle", "요청을 처리할 수 없어요");
        model.put("errorMessage", "다른 사이트에서 보낸 요청은 처리하지 않아요.");
        ModelAndView mav = new ModelAndView("error/application-error", model);
        mav.setStatus(HttpStatus.FORBIDDEN);
        return mav;
    }

    private void recordInterpret(InterpretedNeeds interpreted) {
        try {
            if (!interpreted.succeeded()) {
                insights.record(InsightEvent.INTERPRET_AI, "", null, Conditions.none());
                return;
            }
            NeedsTemplateCatalog.Category category = interpreted.category() == null
                    ? null : templateCatalog.category(interpreted.category());
            Conditions conditions = Conditions.none();
            if (category != null) {
                try {
                    going9.laptopgg.recommendation.Purpose purpose =
                            going9.laptopgg.recommendation.Purpose.valueOf(
                                    String.valueOf(category.extras().get("purpose")));
                    var template = new RecommendationNeeds(interpreted.category(), interpreted.also(),
                            interpreted.budgetWon(), interpreted.changes()).completedTemplate(templateCatalog);
                    Object carryValue = template.fields().get("carry") == null
                            ? null : template.fields().get("carry").must();
                    Object osValue = template.fields().get("os") == null
                            ? null : template.fields().get("os").must();
                    going9.laptopgg.recommendation.Carry carry = carryValue == null ? null
                            : going9.laptopgg.recommendation.Carry.valueOf(String.valueOf(carryValue));
                    java.util.Set<going9.laptopgg.recommendation.OsChoice> os = new java.util.LinkedHashSet<>();
                    if (osValue instanceof List<?> list) {
                        for (Object item : list) {
                            os.add(going9.laptopgg.recommendation.OsChoice.valueOf(String.valueOf(item)));
                        }
                    }
                    conditions = new Conditions(purpose, interpreted.budgetWon(), carry, os);
                } catch (RuntimeException ignored) {
                    conditions = Conditions.none();
                }
            }
            insights.record(InsightEvent.INTERPRET_AI, "", null, conditions);
        } catch (RuntimeException ignored) {
            // Analytics must never block the form handoff.
        }
    }

    private static ModelAndView redirect(UriComponentsBuilder builder) {
        String location = builder.build().encode().toUriString();
        RedirectView redirect = new RedirectView(location, true);
        redirect.setStatusCode(HttpStatus.SEE_OTHER);
        redirect.setExposeModelAttributes(false);
        redirect.setExpandUriTemplateVariables(false);
        redirect.setPropagateQueryParams(false);
        return new ModelAndView(redirect);
    }
}
