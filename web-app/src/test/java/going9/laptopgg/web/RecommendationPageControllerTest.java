package going9.laptopgg.web;

import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.web.view.RecommendationFormPageModel;
import going9.laptopgg.web.view.RecommendationPageModelFactory;
import going9.laptopgg.web.view.RecommendationResultPageModel;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.util.LinkedMultiValueMap;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RecommendationPageControllerTest {
    private final RecommendationPageModelFactory factory = mock(RecommendationPageModelFactory.class);
    private final InsightRecorder insights = mock(InsightRecorder.class);
    private final RecommendationPageController controller = new RecommendationPageController(factory, insights);

    @Test
    void recommendationFormKeepsExpectedModelAttributes() {
        RecommendationFormPageModel formPage = new RecommendationFormPageModel(
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(100), List.of(1.2));
        when(factory.formPage()).thenReturn(formPage);
        ExtendedModelMap model = new ExtendedModelMap();
        NeedsForm needsForm = new NeedsForm();

        String viewName = controller.showRecommendationForm(model, needsForm, null, null);

        assertThat(viewName).isEqualTo("recommendation-form");
        assertThat(model.get("fab")).isNull();
        assertThat(model.get("seo")).isNotNull();
        assertThat(model.get("needsForm")).isSameAs(needsForm);
        assertThat(model.get("formPage")).isSameAs(formPage);
        assertThat(model.get("noindex")).isEqualTo(false);
        assertThat(model.get("fromText")).isEqualTo(false);
        assertThat(model.get("asked")).isEqualTo(List.of());
        assertThat(model.get("questionOrder"))
                .isEqualTo(List.of("PURPOSE", "CARRY", "BUDGET", "OS", "MORE"));
    }

    @Test
    void formFromTextShowsSummaryAskMarkersAndQuestionOrder() {
        when(factory.formPage()).thenReturn(new RecommendationFormPageModel(
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(100), List.of(1.2)));
        NeedsForm form = new NeedsForm();
        form.setBudget("");
        form.setPurpose("DOCUMENT");
        form.setCarry("");
        ExtendedModelMap model = new ExtendedModelMap();

        controller.showRecommendationForm(model, form, "text", List.of("OS", "BUDGET", "CARRY"));

        assertThat(model.get("fromText")).isEqualTo(true);
        assertThat(model.get("asked")).isEqualTo(List.of("CARRY", "BUDGET", "OS"));
        assertThat(model.get("questionOrder"))
                .isEqualTo(List.of("CARRY", "BUDGET", "OS", "PURPOSE", "MORE"));
        assertThat(model.get("firstAskAnchorId")).isNull();
        assertThat(model.get("firstAskLabel")).isNull();
        assertThat(String.valueOf(model.get("interpretSummary"))).contains("문서·강의");
    }

    @Test
    @SuppressWarnings("unchecked")
    void askedQuestionsAndSummaryFollowDefaultOrderAndPurposeAskedKeepsAlsoGroup() {
        when(factory.formPage()).thenReturn(new RecommendationFormPageModel(
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(100), List.of(1.2)));
        NeedsForm form = new NeedsForm();
        form.setBudget("120");
        form.setPurpose("DOCUMENT");
        form.setCarry("DAILY");
        form.setOs(List.of("MACOS"));
        ExtendedModelMap allAsked = new ExtendedModelMap();

        controller.showRecommendationForm(allAsked, form, "text", List.of("OS", "BUDGET", "CARRY", "PURPOSE"));

        assertThat(allAsked.get("asked")).isEqualTo(List.of("PURPOSE", "CARRY", "BUDGET", "OS"));
        assertThat(allAsked.get("questionOrder"))
                .isEqualTo(List.of("PURPOSE", "CARRY", "BUDGET", "OS", "MORE"));

        ExtendedModelMap purposeAsked = new ExtendedModelMap();
        controller.showRecommendationForm(purposeAsked, form, "text", List.of("PURPOSE"));
        assertThat(purposeAsked.get("questionOrder"))
                .isEqualTo(List.of("PURPOSE", "CARRY", "BUDGET", "OS", "MORE"));

        ExtendedModelMap summary = new ExtendedModelMap();
        controller.showRecommendationForm(summary, form, "text", List.of());
        assertThat((List<String>) summary.get("interpretSummary"))
                .containsExactly("문서·강의", "매일 휴대", "최대 120만원", "맥북도 괜찮아요");
    }

    @Test
    void resultPageUsesNoindexAndFactoryModel() {
        NeedsForm needsForm = new NeedsForm();
        RecommendationResultPageModel result = new RecommendationResultPageModel(
                needsForm, List.of(), "문서·강의 · 가끔 휴대 · 150만원 · 윈도우",
                "/recommends?budget=150", "DOCUMENT", 1_500_000, "SOMETIMES", "WINDOWS_PREINSTALLED",
                null, null, null, null, List.of(), List.of(), null, List.of(), List.of(), List.of());
        when(factory.resultPage(needsForm)).thenReturn(result);
        ExtendedModelMap model = new ExtendedModelMap();

        String viewName = controller.showRecommendationResult(model, needsForm);

        assertThat(viewName).isEqualTo("recommendation-result");
        assertThat(model.get("result")).isSameAs(result);
        assertThat(model.get("needsForm")).isSameAs(needsForm);
        assertThat(model.get("noindex")).isEqualTo(true);
        verify(insights).record(eq(InsightEvent.RESULT_EMPTY), eq(""), isNull(), any());
    }

    @Test
    void legacyPostRedirectsWith303ToShareableResultUrl() {
        LinkedMultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("budget", "950000");
        params.add("useCase", "OFFICE_STUDY");
        params.add("screenSizes", "14");

        ResponseEntity<Void> response = controller.legacyRecommendationSubmit(params);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SEE_OTHER);
        assertThat(response.getHeaders().getLocation()).hasToString(
                "/recommends/result?budget=950000&useCase=OFFICE_STUDY&screenSizes=14");
    }
}
