package going9.laptopgg.ai;

import going9.laptopgg.advice.CategoryPriceService;
import going9.laptopgg.advice.NeedsParseResult;
import going9.laptopgg.advice.NeedsQueryService;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.web.HomePageController;
import going9.laptopgg.web.MyQuestions;
import going9.laptopgg.web.UnmatchedCookieService;
import going9.laptopgg.web.view.ConditionUrls;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class SentenceInterpretConditionsTest {
    @Test
    void asTierMustForOfficeSurvivesInterpretAndBudgetStep() {
        assertInterpretedSet(
                "문서용 AS 잘 되는 거",
                "OFFICE", null, null,
                new NeedsTemplateDraft.ChangeDraft("asTier", "2", "MUST", "AS 잘 되는 거"),
                "asTier:MUST:2");
    }

    @Test
    void asTierMustForDeveloperWithBudgetSurvivesInterpret() {
        String location = interpret(
                "개발용 AS 좋은 걸로 200만원",
                "DEVELOPER", 2_000_000, "200만원",
                new NeedsTemplateDraft.ChangeDraft("asTier", "2", "MUST", "AS 좋은 걸로"));
        assertThat(location).startsWith("/recommends/result?")
                .contains("category=DEVELOPER", "budget=2000000", "set=asTier:MUST:2");
    }

    @Test
    void ramMustSurvivesWhenSentenceHasNumberAndUnitButQuoteDoesNot() {
        assertInterpretedSet(
                "코딩용 32gb",
                "DEVELOPER", null, null,
                new NeedsTemplateDraft.ChangeDraft("ram", "32", "MUST", "코딩용"),
                "ram:MUST:32");
    }

    @Test
    void ramMustSurvivesWithKoreanGigaUnitInSentence() {
        assertInterpretedSet(
                "코딩용 램 32기가",
                "DEVELOPER", null, null,
                new NeedsTemplateDraft.ChangeDraft("ram", "32", "MUST", "코딩용"),
                "ram:MUST:32");
    }

    @Test
    void guessedBatteryFromOutletSentenceSurvivesAsGuessInResultUrl() {
        String sentence = "대학 새내기예요. 매일 학교에 들고 가서 강의 필기하고 조별 과제 할 건데 "
                + "강의실에 콘센트가 거의 없어요. 95만 원까지 쓸 수 있어요.";
        String location = interpret(
                sentence, "STUDENT", 950_000, "95만 원까지",
                new NeedsTemplateDraft.ChangeDraft(
                        "battery", "75", "MUST", "강의실에 콘센트가 거의 없어요"));

        assertThat(location).startsWith("/recommends/result?")
                .contains("category=STUDENT", "budget=950000", "set=battery:GUESS:75");
        Map<String, List<String>> params = new LinkedHashMap<>();
        MultiValueMap<String, String> query = UriComponentsBuilder.fromUriString(location).build().getQueryParams();
        query.forEach((key, values) -> params.put(key, values));
        NeedsTemplateCatalog catalog = new NeedsTemplateCatalog();
        NeedsQueryService queryService = new NeedsQueryService(catalog);
        NeedsParseResult parsed = queryService.parse(params, true);
        assertThat(parsed.valid()).isTrue();
        var template = parsed.needs().completedTemplate(catalog);
        assertThat(template.fields().get("battery").must()).isNull();
        assertThat(template.fields().get("battery").want()).isEqualTo(75L);
        assertThat(template.fields().get("battery").source()).isEqualTo("CATEGORY");
    }

    @Test
    void guessedWantsFromOccupationOnlyDoNotRemainInResultUrl() {
        String sentence = "직장인인데";
        String content = AiTestSupport.draftJson(
                "OFFICE", 1_500_000, sentence,
                new NeedsTemplateDraft.ChangeDraft("weight", "1.4", "WANT", sentence),
                new NeedsTemplateDraft.ChangeDraft("battery", "65", "WANT", sentence),
                new NeedsTemplateDraft.ChangeDraft("ram", "16", "WANT", sentence),
                new NeedsTemplateDraft.ChangeDraft("screenMin", "15", "WANT", sentence),
                new NeedsTemplateDraft.ChangeDraft("storage", "512", "WANT", sentence),
                new NeedsTemplateDraft.ChangeDraft("brightness", "300", "WANT", sentence),
                new NeedsTemplateDraft.ChangeDraft("asTier", "2", "WANT", sentence),
                new NeedsTemplateDraft.ChangeDraft("usbC", "true", "WANT", sentence));
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                AiTestSupport.chatResponse(content))) {
            HomePageController controller = new HomePageController(
                    mock(PublicCatalog.class),
                    fixture.needs,
                    mock(InsightRecorder.class),
                    fixture.catalog,
                    mock(CategoryPriceService.class),
                    new NeedsQueryService(fixture.catalog),
                    new UnmatchedCookieService(),
                    mock(MyQuestions.class));
            ModelAndView mav = controller.interpret(
                    sentence, new MockHttpServletRequest(), new MockHttpServletResponse());
            String location = ((RedirectView) mav.getView()).getUrl();

            assertThat(location).startsWith("/recommends/result?")
                    .contains("category=OFFICE", "budget=1500000")
                    .doesNotContain("set=", "weight", "battery", "screenMin", "storage", "brightness", "asTier", "usbC");
        }
    }

    private static void assertInterpretedSet(
            String sentence, String category, Integer budget, String budgetQuote,
            NeedsTemplateDraft.ChangeDraft change, String expectedSet) {
        String location = interpret(sentence, category, budget, budgetQuote, change);
        assertThat(location).startsWith("/recommends/ask?")
                .contains("category=" + category, "set=" + expectedSet);
        Map<String, List<String>> params = new LinkedHashMap<>();
        MultiValueMap<String, String> query = UriComponentsBuilder.fromUriString(location).build().getQueryParams();
        query.forEach((key, values) -> params.put(key, values));
        params.computeIfAbsent("budget", ignored -> new java.util.ArrayList<>()).add("1500000");
        NeedsQueryService queryService = new NeedsQueryService(new NeedsTemplateCatalog());
        NeedsParseResult parsed = queryService.parse(params, true);
        assertThat(parsed.valid()).isTrue();
        String resultUrl = ConditionUrls.withConditions(
                "/recommends/result", queryService.toQueryParams(parsed.needs()));
        assertThat(resultUrl).contains("set=" + expectedSet);
    }

    private static String interpret(
            String sentence, String category, Integer budget, String budgetQuote,
            NeedsTemplateDraft.ChangeDraft change) {
        String content = AiTestSupport.draftJson(category, budget, budgetQuote, change);
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                AiTestSupport.chatResponse(content))) {
            HomePageController controller = new HomePageController(
                    mock(PublicCatalog.class),
                    fixture.needs,
                    mock(InsightRecorder.class),
                    fixture.catalog,
                    mock(CategoryPriceService.class),
                    new NeedsQueryService(fixture.catalog),
                    new UnmatchedCookieService(),
                    mock(MyQuestions.class));
            ModelAndView mav = controller.interpret(
                    sentence, new MockHttpServletRequest(), new MockHttpServletResponse());
            return ((RedirectView) mav.getView()).getUrl();
        }
    }
}
