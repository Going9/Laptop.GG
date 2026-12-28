package going9.laptopgg.web;

import going9.laptopgg.advice.CategoryPriceService;
import going9.laptopgg.advice.NeedsQueryService;
import going9.laptopgg.advice.RecommendationNeeds;
import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.web.view.RecommendationFormPageModel;
import going9.laptopgg.web.view.RecommendationPageModelFactory;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RecommendationFormRenderingTest {
    private final NeedsTemplateCatalog catalog = new NeedsTemplateCatalog();
    private final RecommendationPageModelFactory factory = mock(RecommendationPageModelFactory.class);
    private final NeedsQueryService queryService = new NeedsQueryService(catalog);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
                    new RecommendationPageController(factory, mock(InsightRecorder.class), queryService,
                            catalog, mock(CategoryPriceService.class), new UnmatchedCookieService()))
            .setViewResolvers(new InternalResourceViewResolver("/WEB-INF/views/", ".html"))
            .build();

    @Test
    void conditionPickerBindsNewQueryAndShowsCatalogLabels() throws Exception {
        when(factory.formPage(any())).thenAnswer(invocation -> new RecommendationFormPageModel(
                List.of(), null, null, null, null, null, List.of(), "{}"));
        MvcResult result = mvc.perform(get("/recommends")
                        .param("category", "COMMUTER")
                        .param("budget", "1500000")
                        .param("set", "weight:MUST:1.3"))
                .andExpect(status().isOk())
                .andReturn();
        RecommendationNeeds needs = (RecommendationNeeds) result.getModelAndView().getModel().get("needs");
        assertThat(needs.category()).isEqualTo("COMMUTER");
        assertThat(needs.budgetWon()).isEqualTo(1_500_000);
        assertThat(needs.changes()).hasSize(1);
        assertThat(needs.changes().get(0).field()).isEqualTo("weight");
    }

    @Test
    void legacyFormQueryRedirects303ToCanonicalNewConditionUrl() throws Exception {
        mvc.perform(get("/recommends")
                        .param("budget", "1500000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED")
                        .param("minRam", "32")
                        .param("must", "ram"))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("/recommends?"),
                        org.hamcrest.Matchers.containsString("category=STUDENT"),
                        org.hamcrest.Matchers.containsString("budget=1500000"),
                        org.hamcrest.Matchers.containsString("set=ram:MUST:32"))));
    }

    @Test
    void legacyPostRedirects303ToCanonicalNewConditionResultUrl() throws Exception {
        mvc.perform(post("/recommends")
                        .param("budget", "1500000")
                        .param("maxWeightKg", "1.5")
                        .param("useCase", "CREATOR")
                        .param("screenSizes", "14", "16"))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("/recommends/result?"),
                        org.hamcrest.Matchers.containsString("category=PHOTO"),
                        org.hamcrest.Matchers.containsString("budget=1500000"),
                        org.hamcrest.Matchers.containsString("set=weight:MUST:1.5"),
                        org.hamcrest.Matchers.containsString("set=screenMin:MUST:14"),
                        org.hamcrest.Matchers.containsString("set=screenMax:MUST:16"))))
                .andExpect(header().string("Location",
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("useCase"))));
    }
}
