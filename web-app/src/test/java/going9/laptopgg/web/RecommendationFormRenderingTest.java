package going9.laptopgg.web;

import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.web.view.RecommendationFormPageModel;
import going9.laptopgg.web.view.RecommendationPageModelFactory;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RecommendationFormRenderingTest {
    private final RecommendationPageModelFactory factory = mock(RecommendationPageModelFactory.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
                    new RecommendationPageController(factory, mock(InsightRecorder.class)))
            .setViewResolvers(new InternalResourceViewResolver("/WEB-INF/views/", ".html"))
            .build();

    @Test
    void conditionEditingBindsUnprefixedNewQueryFieldsAndRetainsSelections() throws Exception {
        when(factory.formPage()).thenReturn(new RecommendationFormPageModel(
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(1_000_000), List.of(1.2)));

        var result = mvc.perform(get("/recommends")
                        .param("budget", "1234567")
                        .param("maxWeight", "1.4")
                        .param("must", "weight")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn();
        NeedsForm form = (NeedsForm) result.getModelAndView().getModel().get("needsForm");
        assertThat(form.getBudget()).isEqualTo("1234567");
        assertThat(form.getMaxWeight()).isEqualTo("1.4");
        assertThat(form.getMust()).containsExactly("weight");
        assertThat(form.getOs()).containsExactly("WINDOWS_PREINSTALLED");
    }

    @Test
    void legacyPostRetainsQueryValuesIn303Location() throws Exception {
        mvc.perform(post("/recommends")
                        .param("budget", "1500000")
                        .param("maxWeightKg", "1.5")
                        .param("useCase", "CREATOR")
                        .param("screenSizes", "14", "16"))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("/recommends/result?"),
                        org.hamcrest.Matchers.containsString("useCase=CREATOR"))));
    }
}
