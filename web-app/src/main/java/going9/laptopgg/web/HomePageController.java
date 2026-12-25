package going9.laptopgg.web;

import going9.laptopgg.ai.AiProperties;
import going9.laptopgg.ai.InterpretedNeeds;
import going9.laptopgg.ai.NeedsInterpreter;
import going9.laptopgg.ai.Question;
import going9.laptopgg.ai.Source;
import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.insight.Conditions;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Purpose;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

@PageController
public class HomePageController {
    private static final List<String> EXAMPLE_PROMPTS = List.of(
            "대학생이고 매일 통학해요. 문서 작업과 가끔 롤을 해요. 예산은 100만원이에요.",
            "재택근무를 주로 하고 가끔 출장을 가요. 코딩을 해요. 예산은 170만원이에요.",
            "영상 편집을 배우고 싶어요. 거의 집에서 써요. 예산은 150만원이에요.");

    private final PublicCatalog catalog;
    private final NeedsInterpreter interpreter;
    private final InsightRecorder insights;
    private final AiProperties aiProperties;
    private final String openAiKey;
    private final String openAiChatKey;

    public HomePageController(
            PublicCatalog catalog,
            NeedsInterpreter interpreter,
            InsightRecorder insights,
            AiProperties aiProperties,
            @Value("${spring.ai.openai.api-key:}") String openAiKey,
            @Value("${spring.ai.openai.chat.api-key:}") String openAiChatKey) {
        this.catalog = catalog;
        this.interpreter = interpreter;
        this.insights = insights;
        this.aiProperties = aiProperties;
        this.openAiKey = openAiKey;
        this.openAiChatKey = openAiChatKey;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAllAttributes(homeModel("", null));
        return "home";
    }

    @PostMapping("/recommends/interpret")
    public ModelAndView interpret(
            @RequestParam(name = "text", required = false) String text,
            HttpServletRequest request) {
        String fetchSite = request.getHeader("Sec-Fetch-Site");
        if (fetchSite != null && "cross-site".equalsIgnoreCase(fetchSite.trim())) {
            return forbidden();
        }
        String raw = text == null ? "" : text;
        if (raw.strip().isEmpty()) {
            return badRequestHome(raw, "어떤 노트북이 필요한지 적어 주세요.");
        }
        if (raw.length() > 500) {
            return badRequestHome(raw, "500자까지 적을 수 있어요.");
        }
        InterpretedNeeds interpreted;
        try {
            interpreted = interpreter.interpret(raw, ClientKeys.of(request));
        } catch (RuntimeException ex) {
            return badRequestHome(raw, "조건을 정리하지 못했어요. 다시 시도해 주세요.");
        }
        recordInterpret(interpreted);
        return redirectToForm(interpreted);
    }

    private Map<String, Object> homeModel(String interpretText, String interpretError) {
        boolean aiEnabled = aiProperties != null && aiProperties.isEnabled()
                && (StringUtils.hasText(openAiKey) || StringUtils.hasText(openAiChatKey));
        List<PublicCatalogCard> recent = catalog.affordableEligible(4);
        Map<String, Object> model = new LinkedHashMap<>();
        model.put("recent", recent);
        model.put("aiEnabled", aiEnabled);
        model.put("interpretText", interpretText == null ? "" : interpretText);
        model.put("interpretError", interpretError);
        model.put("examplePrompts", EXAMPLE_PROMPTS);
        model.put("seo", new CatalogSeo(
                "Laptop.GG · 이 노트북, 사도 될까요?",
                "하는 일과 예산을 알려 주시면 사도 되는 제품과 감수할 점을 함께 알려 드려요.",
                CatalogSeo.SITE_ORIGIN + "/"));
        return model;
    }

    private ModelAndView badRequestHome(String text, String message) {
        ModelAndView mav = new ModelAndView("home", homeModel(text, message));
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
            InsightEvent event = interpreted.source() == Source.AI
                    ? InsightEvent.INTERPRET_AI : InsightEvent.INTERPRET_RULES;
            Conditions conditions = new Conditions(
                    interpreted.primaryPurpose(),
                    interpreted.budgetWon(),
                    interpreted.carry(),
                    new LinkedHashSet<>(interpreted.allowedOs()));
            insights.record(event, "", null, conditions);
        } catch (RuntimeException ignored) {
            // Analytics must never block the form handoff.
        }
    }

    private ModelAndView redirectToForm(InterpretedNeeds interpreted) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath("/recommends");
        builder.queryParam("budget", interpreted.budgetWon() == null ? "" : String.valueOf(interpreted.budgetWon()));
        builder.queryParam("purpose", interpreted.primaryPurpose() == null ? "" : interpreted.primaryPurpose().name());
        for (Purpose purpose : interpreted.secondaryPurposes()) {
            builder.queryParam("also", purpose.name());
        }
        builder.queryParam("carry", interpreted.carry() == null ? "" : interpreted.carry().name());
        for (OsChoice os : interpreted.allowedOs()) {
            builder.queryParam("os", os.name());
        }
        if (Boolean.TRUE.equals(interpreted.hasWindowsLicense())) {
            builder.queryParam("license", "true");
        }
        if (interpreted.priority() != null) {
            builder.queryParam("priority", interpreted.priority().name());
        }
        if (interpreted.maxWeightKg() != null) {
            builder.queryParam("maxWeight", compact(interpreted.maxWeightKg()));
        }
        if (interpreted.minRamGb() != null) {
            builder.queryParam("minRam", interpreted.minRamGb());
        }
        if (interpreted.ramUpgradeable() != null) {
            builder.queryParam("ramUpgrade", interpreted.ramUpgradeable());
        }
        if (interpreted.minStorageGb() != null) {
            builder.queryParam("minStorage", interpreted.minStorageGb());
        }
        if (interpreted.minScreenInch() != null) {
            builder.queryParam("minScreen", interpreted.minScreenInch());
        }
        if (interpreted.maxScreenInch() != null) {
            builder.queryParam("maxScreen", interpreted.maxScreenInch());
        }
        for (String must : NeedsForm.MUST_VALUES) {
            if (interpreted.must().contains(must)) {
                builder.queryParam("must", must);
            }
        }
        builder.queryParam("from", "text");
        for (Question question : interpreted.questions()) {
            builder.queryParam("ask", question.name());
        }
        String location = builder.build().encode().toUriString();
        RedirectView redirect = new RedirectView(location, true);
        redirect.setStatusCode(HttpStatus.SEE_OTHER);
        redirect.setExposeModelAttributes(false);
        redirect.setExpandUriTemplateVariables(false);
        redirect.setPropagateQueryParams(false);
        return new ModelAndView(redirect);
    }

    private static String compact(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}
