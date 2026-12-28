package going9.laptopgg.web;

import going9.laptopgg.advice.CategoryPriceService;
import going9.laptopgg.advice.NeedsQueryService;
import going9.laptopgg.ai.InterpretedNeeds;
import going9.laptopgg.ai.NeedsInterpreter;
import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.ai.NeedsTemplateMerger;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.view.RedirectView;

import java.util.List;
import java.util.Map;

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
    private final NeedsTemplateCatalog templateCatalog = new NeedsTemplateCatalog();
    private final CategoryPriceService priceService = mock(CategoryPriceService.class);
    private final NeedsQueryService queryService = new NeedsQueryService(templateCatalog);
    private final UnmatchedCookieService cookies = new UnmatchedCookieService();
    private final MyQuestions mine = mock(MyQuestions.class);

    private HomePageController controller() {
        return new HomePageController(catalog, interpreter, insights, templateCatalog,
                priceService, queryService, cookies, mine);
    }

    @Test
    void homeLoadsDirectoryOnceAndShowsCategoriesWithCachedStartPrices() {
        when(catalog.publishedForDirectory()).thenReturn(List.of());
        when(catalog.affordableEligible(List.of(), 4)).thenReturn(List.of());
        when(priceService.pricesUsingOffers(List.of())).thenReturn(Map.of("STUDENT", 870_000));
        ExtendedModelMap model = new ExtendedModelMap();
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller().home(model, request, response);

        verify(mine).show(request, response, model);
        assertThat(model.containsKey("aiEnabled")).isFalse();
        assertThat(model.containsKey("examplePrompts")).isFalse();
        @SuppressWarnings("unchecked")
        List<HomePageController.HomeCategoryItem> categories =
                (List<HomePageController.HomeCategoryItem>) model.get("categories");
        assertThat(categories).hasSize(11);
        assertThat(categories.get(0).id()).isEqualTo("STUDENT");
        assertThat(categories.get(0).getStartPriceLabel()).isEqualTo("87만원부터");
        verify(catalog).publishedForDirectory();
    }

    @Test
    void invalidInterpretRerendersHomeWithRecentQuestions() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        ModelAndView mav = controller().interpret("   ", request, response);

        assertThat(mav.getViewName()).isEqualTo("home");
        assertThat(mav.getStatus()).isEqualTo(org.springframework.http.HttpStatus.BAD_REQUEST);
        verify(mine).show(eq(request), eq(response), any());
    }

    @Test
    void interpretFailureRedirectsToCategoryCardWithMessageOnNextPage() {
        when(interpreter.interpret(eq("노트북이 필요해요"), any())).thenReturn(InterpretedNeeds.failed());
        ModelAndView mav = controller().interpret("노트북이 필요해요",
                new MockHttpServletRequest(), new MockHttpServletResponse());

        String location = ((RedirectView) mav.getView()).getUrl();
        assertThat(location).startsWith("/recommends/ask?")
                .contains("failed=interpret")
                .doesNotContain("노트북", "from=text");
        verify(insights).record(eq(InsightEvent.INTERPRET_AI), eq(""), isNull(), any());
    }

    @Test
    void interpretRedirectsToResultWithNewConditionQueryAndUnmatchedCookie() {
        InterpretedNeeds interpreted = new InterpretedNeeds(true, "STUDENT", List.of("LIGHT_GAME"),
                1_200_000,
                List.of(new NeedsTemplateMerger.Change("ram", "MUST", 32L)),
                List.of("터치", "숫자 키패드"));
        when(interpreter.interpret(eq("대학생 예산 120만원 램 32GB 터치 숫자 키패드"), any()))
                .thenReturn(interpreted);
        MockHttpServletResponse response = new MockHttpServletResponse();
        ModelAndView mav = controller().interpret("대학생 예산 120만원 램 32GB 터치 숫자 키패드",
                new MockHttpServletRequest(), response);

        String location = ((RedirectView) mav.getView()).getUrl();
        assertThat(location).startsWith("/recommends/result?")
                .contains("category=STUDENT", "also=LIGHT_GAME", "budget=1200000", "set=ram:MUST:32")
                .doesNotContain("문장", "터치", "숫자");
        String cookie = response.getHeader("Set-Cookie");
        assertThat(cookie).contains("needs_unmatched=", "Path=/recommends", "HttpOnly", "SameSite=Lax",
                "Max-Age=600");
        verify(insights).record(eq(InsightEvent.INTERPRET_AI), eq(""), isNull(), any());
    }

    @Test
    void interpretRedirectsToQuestionCardPreservingNewConditionsWhenIncomplete() {
        InterpretedNeeds interpreted = new InterpretedNeeds(true, null, List.of(), 1_200_000,
                List.of(new NeedsTemplateMerger.Change("ram", "WANT", 32L)), List.of());
        when(interpreter.interpret(eq("예산 120만원 램 32GB"), any())).thenReturn(interpreted);
        ModelAndView mav = controller().interpret("예산 120만원 램 32GB",
                new MockHttpServletRequest(), new MockHttpServletResponse());

        String location = ((RedirectView) mav.getView()).getUrl();
        assertThat(location).startsWith("/recommends/ask?")
                .contains("budget=1200000", "set=ram:WANT:32")
                .doesNotContain("purpose=", "carry=", "요청");
    }

    @Test
    void interpretRejectsCrossSiteBeforeCallingInterpreter() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Sec-Fetch-Site", "cross-site");
        ModelAndView mav = controller().interpret("대학생이고 예산은 100만원이에요.",
                request, new MockHttpServletResponse());

        assertThat(mav.getViewName()).isEqualTo("error/application-error");
        assertThat(mav.getStatus()).isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);
        verifyNoInteractions(interpreter, insights);
    }
}
