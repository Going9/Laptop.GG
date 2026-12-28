package going9.laptopgg.web;

import going9.laptopgg.advice.CategoryPriceService;
import going9.laptopgg.advice.NeedsQueryService;
import going9.laptopgg.advice.RecommendationNeeds;
import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.web.view.RecommendationCardPageModel;
import going9.laptopgg.web.view.RecommendationFormPageModel;
import going9.laptopgg.web.view.RecommendationPageModelFactory;
import going9.laptopgg.web.view.RecommendationResultPageModel;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.view.RedirectView;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RecommendationPageControllerTest {
    private final NeedsTemplateCatalog catalog = new NeedsTemplateCatalog();
    private final NeedsQueryService queryService = new NeedsQueryService(catalog);
    private final RecommendationPageModelFactory factory = mock(RecommendationPageModelFactory.class);
    private final InsightRecorder insights = mock(InsightRecorder.class);
    private final CategoryPriceService priceService = mock(CategoryPriceService.class);
    private final UnmatchedCookieService cookies = new UnmatchedCookieService();
    private final RecommendationPageController controller = new RecommendationPageController(
            factory, insights, queryService, catalog, priceService, cookies);

    @Test
    void questionCardAsksCategoryWhenMissingAndProvidesCatalogChoices() {
        when(priceService.budgetPresets(any())).thenReturn(List.of());
        MockHttpServletRequest request = new MockHttpServletRequest();
        ModelAndView mav = controller.showQuestionCard(request);

        RecommendationCardPageModel card = (RecommendationCardPageModel) mav.getModel().get("card");
        assertThat(card.question()).isEqualTo("CATEGORY");
        assertThat(card.field()).isEqualTo("category");
        assertThat(card.choices()).hasSize(11);
        assertThat(mav.getModel().get("noindex")).isEqualTo(true);
    }

    @Test
    void questionCardAsksBudgetFromCategoryStartPriceAndRedirectsWhenBothPresent() {
        when(priceService.budgetPresets("COMMUTER")).thenReturn(
                List.of(1_100_000, 1_400_000, 1_700_000, 2_100_000));
        MockHttpServletRequest askBudget = new MockHttpServletRequest();
        askBudget.setParameter("category", "COMMUTER");
        ModelAndView budget = controller.showQuestionCard(askBudget);
        RecommendationCardPageModel card = (RecommendationCardPageModel) budget.getModel().get("card");
        assertThat(card.question()).isEqualTo("BUDGET");
        assertThat(card.categoryLabel()).isEqualTo("이동 많은 직장인");
        assertThat(card.choices()).extracting(RecommendationCardPageModel.Choice::label)
                .containsExactly("110만원", "140만원", "170만원", "210만원");
        assertThat(card.budgetInput()).isTrue();

        MockHttpServletRequest complete = new MockHttpServletRequest();
        complete.setParameter("category", "COMMUTER");
        complete.setParameter("budget", "1500000");
        complete.setParameter("set", "weight:MUST:1.3");
        ModelAndView redirect = controller.showQuestionCard(complete);
        assertThat(redirect.getView()).isInstanceOf(RedirectView.class);
        String location = ((RedirectView) redirect.getView()).getUrl();
        assertThat(location).startsWith("/recommends/result?")
                .contains("category=COMMUTER", "budget=1500000", "set=weight:MUST:1.3");
    }

    @Test
    void failedInterpretCardShowsNotice() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("failed", "interpret");
        ModelAndView mav = controller.showQuestionCard(request);
        assertThat(mav.getModel().get("notice")).isEqualTo("문장을 읽지 못했어요. 쓰는 일을 골라 주세요.");
    }

    @Test
    void resultPageUsesNoindexFactoryModelAndClearsUnmatchedCookie() {
        when(factory.resultPage(any(), anyList(), anyList())).thenReturn(new RecommendationResultPageModel(
                RecommendationNeeds.empty(), null, "/recommends?category=COMMUTER", List.of(), List.of(), 0,
                null, null, null, null, null, null, null, null, null, null, List.of(), List.of(),
                List.of(), null, List.of(), List.of(), List.of()));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("category", "COMMUTER");
        request.setParameter("budget", "1500000");
        MockHttpServletResponse response = new MockHttpServletResponse();
        ModelAndView mav = controller.showRecommendationResult(request, response);
        assertThat(mav.getViewName()).isEqualTo("recommendation-result");
        assertThat(mav.getModel().get("noindex")).isEqualTo(true);
        assertThat(mav.getModel().get("result")).isNotNull();
    }

    @Test
    void legacyResultUrlRedirects303ToNewConditionAddress() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("budget", "950000");
        request.setParameter("purpose", "DOCUMENT");
        request.setParameter("carry", "HOME");
        request.setParameter("os", "WINDOWS_PREINSTALLED");
        ModelAndView mav = controller.showRecommendationResult(request, new MockHttpServletResponse());
        assertThat(mav.getView()).isInstanceOf(RedirectView.class);
        String location = ((RedirectView) mav.getView()).getUrl();
        assertThat(location).startsWith("/recommends/result?")
                .contains("category=OFFICE", "budget=950000")
                .doesNotContain("purpose=", "carry=", "os=");
    }

    @Test
    void legacyPostRedirects303ToCanonicalResultUrl() {
        LinkedMultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("budget", "950000");
        params.add("useCase", "OFFICE_STUDY");
        params.add("screenSizes", "14");
        ResponseEntity<Void> response = controller.legacyRecommendationSubmit(params);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SEE_OTHER);
        assertThat(response.getHeaders().getLocation().toString())
                .startsWith("/recommends/result?")
                .contains("category=OFFICE", "budget=950000", "set=screenMin:MUST:14", "set=screenMax:MUST:14")
                .doesNotContain("useCase");
    }
}
