package going9.laptopgg.web;

import going9.laptopgg.advice.CategoryPriceService;
import going9.laptopgg.advice.NeedsParseResult;
import going9.laptopgg.advice.NeedsQueryService;
import going9.laptopgg.advice.RecommendationNeeds;
import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.insight.Conditions;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.web.view.ConditionChipView;
import going9.laptopgg.web.view.ConditionUrls;
import going9.laptopgg.web.view.RecommendationCardPageModel;
import going9.laptopgg.web.view.RecommendationPageModelFactory;
import going9.laptopgg.web.view.RecommendationResultPageModel;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.Model;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@PageController
public class RecommendationPageController {
    private final RecommendationPageModelFactory factory;
    private final InsightRecorder insights;
    private final NeedsQueryService queryService;
    private final NeedsTemplateCatalog templateCatalog;
    private final CategoryPriceService categoryPriceService;
    private final UnmatchedCookieService unmatchedCookieService;

    public RecommendationPageController(RecommendationPageModelFactory factory, InsightRecorder insights,
                                        NeedsQueryService queryService, NeedsTemplateCatalog templateCatalog,
                                        CategoryPriceService categoryPriceService,
                                        UnmatchedCookieService unmatchedCookieService) {
        this.factory = factory;
        this.insights = insights;
        this.queryService = queryService;
        this.templateCatalog = templateCatalog;
        this.categoryPriceService = categoryPriceService;
        this.unmatchedCookieService = unmatchedCookieService;
    }

    @GetMapping("/recommends")
    public ModelAndView showRecommendationForm(HttpServletRequest request) {
        NeedsParseResult parsed = queryService.parse(request, false);
        if (parsed.legacy() && parsed.valid()) {
            return redirectView("/recommends?" + encodeParams(queryService.toQueryParams(parsed.needs())));
        }
        RecommendationNeeds needs = parsed.needs();
        Map<String, Object> model = new LinkedHashMap<>();
        model.put("needs", needs);
        model.put("errors", parsed.errors());
        model.put("formPage", factory.formPage(needs));
        model.put("budgetInputValue", queryService.budgetInputValue(needs));
        model.put("baseCategory", needs.category() == null ? "" : needs.category());
        model.put("baseAlso", needs.also());
        model.put("baseBudget", needs.budgetWon() == null ? "" : String.valueOf(needs.budgetWon()));
        model.put("changedFields", String.join(",", queryService.changedFields(needs)));
        model.put("existingSet", queryService.toQueryParams(needs).getOrDefault("set", List.of()));
        model.put("seo", new CatalogSeo(
                "Laptop.GG · 노트북 추천",
                "예산과 하는 일, 휴대 조건을 고르면 조건에 맞는 노트북을 골라 드려요.",
                CatalogSeo.SITE_ORIGIN + "/recommends"));
        model.put("noindex", false);
        return new ModelAndView("recommendation-form", model);
    }

    @GetMapping("/recommends/ask")
    public ModelAndView showQuestionCard(HttpServletRequest request) {
        NeedsParseResult parsed = queryService.parse(request, false);
        RecommendationNeeds needs = parsed.needs();
        String category = needs.category();
        Integer budget = needs.budgetWon();
        boolean failed = "interpret".equalsIgnoreCase(request.getParameter("failed"));
        if (category == null) {
            RecommendationCardPageModel card = categoryCard(needs, budget != null);
            Map<String, Object> model = cardModel(card, needs, "category", failed);
            return new ModelAndView("recommendation-card", model);
        }
        if (budget == null) {
            RecommendationCardPageModel card = budgetCard(needs);
            Map<String, Object> model = cardModel(card, needs, "budget", failed);
            return new ModelAndView("recommendation-card", model);
        }
        return redirectView("/recommends/result?" + encodeParams(queryService.toQueryParams(needs)));
    }

    private Map<String, Object> cardModel(
            RecommendationCardPageModel card, RecommendationNeeds needs, String currentField, boolean failed) {
        Map<String, List<String>> hidden = new LinkedHashMap<>(queryService.toQueryParams(needs));
        hidden.remove(currentField);
        if ("category".equals(currentField)) {
            hidden.remove("category");
        }
        Map<String, Object> model = new LinkedHashMap<>();
        model.put("card", card);
        model.put("hiddenParams", hidden);
        model.put("askTotal", card.total());
        model.put("noindex", true);
        model.put("notice", failed ? "문장을 읽지 못했어요. 쓰는 일을 골라 주세요." : null);
        return model;
    }

    private RecommendationCardPageModel categoryCard(RecommendationNeeds needs, boolean budgetPresent) {
        List<RecommendationCardPageModel.Choice> choices = templateCatalog.categories().stream()
                .map(category -> new RecommendationCardPageModel.Choice(
                        category.name(), List.of(category.id())))
                .toList();
        int total = budgetPresent ? 1 : 2;
        String progress = total >= 2 ? "1 / 2" : null;
        return new RecommendationCardPageModel(
                "CATEGORY", "주로 무엇을 하세요?", "category", progress, 1, total, choices, false, null);
    }

    private RecommendationCardPageModel budgetCard(RecommendationNeeds needs) {
        List<RecommendationCardPageModel.Choice> choices = new ArrayList<>();
        for (Integer preset : categoryPriceService.budgetPresets(needs.category())) {
            String label = (preset / 10_000) + "만원";
            choices.add(new RecommendationCardPageModel.Choice(label, List.of(String.valueOf(preset))));
        }
        NeedsTemplateCatalog.Category selected = templateCatalog.category(needs.category());
        return new RecommendationCardPageModel(
                "BUDGET", "예산은 얼마까지 괜찮으세요?", "budget", null, 1, 1,
                List.copyOf(choices), true, selected == null ? null : selected.name());
    }

    @GetMapping("/recommends/result")
    public ModelAndView showRecommendationResult(
            HttpServletRequest request, HttpServletResponse response) {
        boolean formSubmission = isFormSubmission(request);
        NeedsParseResult parsed = formSubmission
                ? queryService.parseForm(toMultiValueMap(request))
                : queryService.parse(request, true);
        if ((formSubmission || parsed.legacy()) && parsed.valid()) {
            return redirectView("/recommends/result?" + encodeParams(queryService.toQueryParams(parsed.needs())));
        }
        List<String> unmatched = parsed.valid()
                ? unmatchedCookieService.readAndClear(request, response)
                : List.of();
        RecommendationResultPageModel result = factory.resultPage(parsed.needs(), parsed.errors(), unmatched);
        if (result.errors().isEmpty() && !InsightHttp.isBot(request)) {
            recordResult(result);
        }
        Map<String, Object> model = new LinkedHashMap<>();
        model.put("noindex", true);
        model.put("needs", parsed.needs());
        model.put("result", result);
        var questionParams = new LinkedHashMap<>(queryService.toQueryParams(parsed.needs()));
        var ids = Stream.of(result.a(), result.b()).filter(Objects::nonNull)
                .map(pick -> String.valueOf(pick.id())).collect(Collectors.joining(","));
        if (!ids.isEmpty()) {
            questionParams.put("laptops", List.of(ids));
        }
        model.put("questionUrl", ConditionUrls.withConditions("/questions/new", questionParams));
        return new ModelAndView("recommendation-result", model);
    }

    @PostMapping("/recommends")
    public ResponseEntity<Void> legacyRecommendationSubmit(
            @RequestParam MultiValueMap<String, String> parameters) {
        NeedsParseResult parsed = queryService.parse(parameters, false);
        String location;
        if (parsed.valid()) {
            Map<String, List<String>> query = queryService.toQueryParams(parsed.needs());
            location = "/recommends/result" + (query.isEmpty() ? "" : "?" + encodeParams(query));
        } else {
            MultiValueMap<String, String> query = new LinkedMultiValueMap<>(parameters);
            URI uri = UriComponentsBuilder.fromPath("/recommends/result")
                    .queryParams(query).build().encode().toUri();
            location = uri.toString();
        }
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(URI.create(location)).build();
    }

    private void recordResult(RecommendationResultPageModel result) {
        try {
            Purpose purpose = result.trackingPurpose() == null ? null : Purpose.valueOf(result.trackingPurpose());
            Carry carry = result.trackingCarry() == null ? null : Carry.valueOf(result.trackingCarry());
            Set<OsChoice> os = new LinkedHashSet<>();
            if (result.trackingOs() != null && !result.trackingOs().isBlank()) {
                for (String value : result.trackingOs().split(",")) {
                    if (!value.isBlank()) {
                        os.add(OsChoice.valueOf(value.trim()));
                    }
                }
            }
            Conditions conditions = new Conditions(purpose, result.trackingBudgetWon(), carry, os);
            if (result.a() != null) {
                insights.record(InsightEvent.RESULT_SHOWN, "A", result.a().id(), conditions);
            } else {
                insights.record(InsightEvent.RESULT_EMPTY, "", null, conditions);
            }
        } catch (RuntimeException ignored) {
            // Result rendering must not depend on analytics storage.
        }
    }

    private static boolean isFormSubmission(HttpServletRequest request) {
        if (request.getParameterMap().containsKey("baseCategory")) {
            return true;
        }
        for (String key : request.getParameterMap().keySet()) {
            if (key.startsWith("must_") || key.startsWith("want_")) {
                return true;
            }
        }
        return false;
    }

    private static MultiValueMap<String, String> toMultiValueMap(HttpServletRequest request) {
        LinkedMultiValueMap<String, String> result = new LinkedMultiValueMap<>();
        for (Map.Entry<String, String[]> entry : request.getParameterMap().entrySet()) {
            for (String value : entry.getValue() == null ? new String[0] : entry.getValue()) {
                result.add(entry.getKey(), value);
            }
        }
        return result;
    }

    private static String encodeParams(Map<String, List<String>> params) {
        MultiValueMap<String, String> query = new LinkedMultiValueMap<>();
        params.forEach((key, values) -> values.forEach(value -> query.add(key, value)));
        return UriComponentsBuilder.newInstance().queryParams(query).build().encode().toUriString()
                .replaceFirst("^\\?", "");
    }

    private static ModelAndView redirectView(String location) {
        RedirectView redirect = new RedirectView(location, true);
        redirect.setStatusCode(HttpStatus.SEE_OTHER);
        redirect.setExposeModelAttributes(false);
        redirect.setExpandUriTemplateVariables(false);
        redirect.setPropagateQueryParams(false);
        return new ModelAndView(redirect);
    }
}
