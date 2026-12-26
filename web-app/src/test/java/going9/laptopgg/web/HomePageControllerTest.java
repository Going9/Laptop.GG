package going9.laptopgg.web;

import going9.laptopgg.ai.InterpretedNeeds;
import going9.laptopgg.ai.NeedsInterpreter;
import going9.laptopgg.ai.Question;
import going9.laptopgg.ai.Source;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.view.RedirectView;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class HomePageControllerTest {
    private final PublicCatalog catalog = mock(PublicCatalog.class);
    private final NeedsInterpreter interpreter = mock(NeedsInterpreter.class);
    private final InsightRecorder insights = mock(InsightRecorder.class);

    @Test
    void homeRequestsFourAffordableEligibleItemsWithoutRemovedAiNoticeModel() {
        when(catalog.affordableEligible(4)).thenReturn(List.of());
        ExtendedModelMap model = new ExtendedModelMap();
        new HomePageController(catalog, interpreter, insights).home(model);
        assertThat(model.containsKey("aiEnabled")).isFalse();
        verify(catalog).affordableEligible(4);
    }

    @Test
    void interpretRecordsAiEventAndRedirectsToQuestionCardWhenFieldsMissing() {
        InterpretedNeeds interpreted = new InterpretedNeeds(
                null, null, List.of(), null, List.of(), null, null,
                null, null, null, null, null, null, java.util.Set.of(), List.of(),
                List.of(Question.BUDGET, Question.PURPOSE, Question.CARRY, Question.OS), Source.AI);
        when(interpreter.interpret(eq("노트북이 필요해요"), any())).thenReturn(interpreted);
        HomePageController controller = new HomePageController(catalog, interpreter, insights);

        ModelAndView mav = controller.interpret("노트북이 필요해요", new MockHttpServletRequest());

        assertThat(mav.getView()).isInstanceOf(RedirectView.class);
        String location = ((RedirectView) mav.getView()).getUrl();
        assertThat(location).startsWith("/recommends/ask?")
                .contains("budget=", "purpose=", "carry=")
                .doesNotContain("from=text", "ask=", "노트북");
        verify(insights).record(eq(InsightEvent.INTERPRET_AI), eq(""), isNull(), any());
    }

    @Test
    void interpretRedirectsToResultWhenAiFoundAllCoreConditions() {
        InterpretedNeeds interpreted = new InterpretedNeeds(
                1_200_000, going9.laptopgg.recommendation.Purpose.DOCUMENT, List.of(),
                going9.laptopgg.recommendation.Carry.DAILY,
                List.of(going9.laptopgg.recommendation.OsChoice.WINDOWS_PREINSTALLED),
                false, null, null, null, null, null, null, null, java.util.Set.of(), List.of(),
                List.of(), Source.AI);
        when(interpreter.interpret(eq("예산 120만원 문서 작업 매일 윈도우"), any())).thenReturn(interpreted);
        HomePageController controller = new HomePageController(catalog, interpreter, insights);

        ModelAndView mav = controller.interpret("예산 120만원 문서 작업 매일 윈도우", new MockHttpServletRequest());

        String location = ((RedirectView) mav.getView()).getUrl();
        assertThat(location).startsWith("/recommends/result?")
                .contains("budget=1200000", "purpose=DOCUMENT", "carry=DAILY", "os=WINDOWS_PREINSTALLED")
                .doesNotContain("from=text", "ask=", "문서", "120만원");
        verify(insights).record(eq(InsightEvent.INTERPRET_AI), eq(""), isNull(), any());
    }

    @Test
    void interpretKeepsConfirmationScreenForRulesFallback() {
        InterpretedNeeds interpreted = new InterpretedNeeds(
                1_200_000, going9.laptopgg.recommendation.Purpose.DOCUMENT, List.of(),
                going9.laptopgg.recommendation.Carry.DAILY,
                List.of(going9.laptopgg.recommendation.OsChoice.WINDOWS_PREINSTALLED),
                false, null, null, null, null, null, null, null, java.util.Set.of(), List.of(),
                List.of(Question.OS), Source.RULES);
        when(interpreter.interpret(eq("규칙 문장"), any())).thenReturn(interpreted);
        HomePageController controller = new HomePageController(catalog, interpreter, insights);

        ModelAndView mav = controller.interpret("규칙 문장", new MockHttpServletRequest());

        String location = ((RedirectView) mav.getView()).getUrl();
        assertThat(location).startsWith("/recommends?")
                .contains("from=text", "ask=OS", "budget=1200000", "purpose=DOCUMENT")
                .doesNotContain("규칙 문장");
        verify(insights).record(eq(InsightEvent.INTERPRET_RULES), eq(""), isNull(), any());
    }

    @Test
    void interpretRejectsCrossSiteBeforeCallingInterpreter() {
        HomePageController controller = new HomePageController(catalog, interpreter, insights);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Sec-Fetch-Site", "cross-site");

        ModelAndView mav = controller.interpret("대학생이고 예산은 100만원이에요.", request);

        assertThat(mav.getViewName()).isEqualTo("error/application-error");
        assertThat(mav.getStatus()).isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);
        verifyNoInteractions(interpreter, insights);
    }
}
