package going9.laptopgg.web;

import going9.laptopgg.ai.AiProperties;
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
    void homeRequestsFourAffordableEligibleItemsAndShowsAiNoticeOnlyWhenEnabledWithKey() {
        when(catalog.affordableEligible(4)).thenReturn(List.of());
        AiProperties enabled = new AiProperties();
        enabled.setEnabled(true);
        ExtendedModelMap on = new ExtendedModelMap();
        new HomePageController(catalog, interpreter, insights, enabled, "key", "").home(on);
        assertThat(on.get("aiEnabled")).isEqualTo(true);
        verify(catalog).affordableEligible(4);

        ExtendedModelMap noKey = new ExtendedModelMap();
        new HomePageController(catalog, interpreter, insights, enabled, "", "").home(noKey);
        assertThat(noKey.get("aiEnabled")).isEqualTo(false);

        ExtendedModelMap disabled = new ExtendedModelMap();
        new HomePageController(catalog, interpreter, insights, new AiProperties(), "key", "").home(disabled);
        assertThat(disabled.get("aiEnabled")).isEqualTo(false);
    }

    @Test
    void interpretRecordsAiEventAndKeepsMissingFieldsBlankInRedirect() {
        InterpretedNeeds interpreted = new InterpretedNeeds(
                null, null, List.of(), null, List.of(), null, null,
                null, null, null, null, null, null, java.util.Set.of(), List.of(),
                List.of(Question.BUDGET, Question.PURPOSE, Question.CARRY, Question.OS), Source.AI);
        when(interpreter.interpret(eq("노트북이 필요해요"), any())).thenReturn(interpreted);
        HomePageController controller = new HomePageController(
                catalog, interpreter, insights, new AiProperties(), "", "");

        ModelAndView mav = controller.interpret("노트북이 필요해요", new MockHttpServletRequest());

        assertThat(mav.getView()).isInstanceOf(RedirectView.class);
        String location = ((RedirectView) mav.getView()).getUrl();
        assertThat(location).contains("budget=", "purpose=", "carry=", "from=text",
                "ask=BUDGET", "ask=PURPOSE", "ask=CARRY", "ask=OS")
                .doesNotContain("노트북");
        verify(insights).record(eq(InsightEvent.INTERPRET_AI), eq(""), isNull(), any());
    }

    @Test
    void interpretRejectsCrossSiteBeforeCallingInterpreter() {
        HomePageController controller = new HomePageController(
                catalog, interpreter, insights, new AiProperties(), "", "");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Sec-Fetch-Site", "cross-site");

        ModelAndView mav = controller.interpret("대학생이고 예산은 100만원이에요.", request);

        assertThat(mav.getViewName()).isEqualTo("error/application-error");
        assertThat(mav.getStatus()).isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);
        verifyNoInteractions(interpreter, insights);
    }
}
