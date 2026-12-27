package going9.laptopgg.web;

import going9.laptopgg.ai.InterpretedNeeds;
import going9.laptopgg.ai.NeedsInterpreter;
import going9.laptopgg.ai.Question;
import going9.laptopgg.ai.Source;
import going9.laptopgg.catalog.CatalogInput;
import going9.laptopgg.catalog.CatalogLaptop;
import going9.laptopgg.catalog.CatalogService;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Priority;
import going9.laptopgg.recommendation.Purpose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.net.URI;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "LAPTOPGG_AFFILIATE_ONLY=true",
        "spring.datasource.url=jdbc:h2:mem:sentence-flow;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SentenceFlowIntegrationTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private CatalogService catalog;

    @MockitoBean
    private NeedsInterpreter interpreter;

    @MockitoBean
    private InsightRecorder insights;

    @BeforeEach
    void fixtures() {
        jdbc.update("delete from laptop_spec_evidence");
        jdbc.update("delete from laptop_offer_price_history");
        jdbc.update("delete from comment");
        jdbc.update("delete from laptop");
        create("문서 추천 노트북", 700_000, 16, 512, 1.2);
        create("영상 추천 노트북", 1_100_000, 32, 1024, 1.5);
    }

    @Test
    void aiWithAllCoreConditionsRedirectsDirectlyToResultAndRecordsEachEventOnce() throws Exception {
        when(interpreter.interpret(eq("문장 원문은 어디에도 남지 않아요"), any())).thenReturn(ai(
                1_200_000, Purpose.DOCUMENT, List.of(Purpose.VIDEO_EDIT), Carry.DAILY,
                List.of(OsChoice.WINDOWS_PREINSTALLED)));

        MvcResult postResult = mvc.perform(post("/recommends/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", "문장 원문은 어디에도 남지 않아요"))
                .andExpect(status().isSeeOther())
                .andReturn();
        String location = postResult.getResponse().getHeader("Location");
        assertThat(location).startsWith("/recommends/result?")
                .contains("budget=1200000", "purpose=DOCUMENT", "also=VIDEO_EDIT", "carry=DAILY",
                        "os=WINDOWS_PREINSTALLED")
                .doesNotContain("from=text", "ask=", "문장", "%EB%AC%B8");
        verify(insights, times(1)).record(eq(InsightEvent.INTERPRET_AI), eq(""), isNull(), any());
        verify(insights, never()).record(eq(InsightEvent.RESULT_SHOWN), any(), any(), any());

        String html = mvc.perform(get(URI.create(location)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("추천 결과", "조건 바꾸기", "문서·강의")
                .doesNotContain("문장 원문은 어디에도 남지 않아요");
        verify(insights, times(1)).record(eq(InsightEvent.RESULT_SHOWN), eq("A"), any(), any());
        verify(insights, times(1)).record(eq(InsightEvent.INTERPRET_AI), eq(""), isNull(), any());
        verify(insights, times(2)).record(any(), any(), any(), any());
    }

    @Test
    void coding32gbKeepsRamMustThroughQuestionCardsToResult() throws Exception {
        when(interpreter.interpret(eq("코딩용 32gb"), any())).thenReturn(new InterpretedNeeds(
                null, Purpose.CODING, List.of(), null, List.of(), null, null,
                null, 32, null, null, null, null, Set.of("ram"),
                List.of(Question.BUDGET, Question.CARRY, Question.OS), Source.AI));

        String location = mvc.perform(post("/recommends/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", "코딩용 32gb"))
                .andExpect(status().isSeeOther())
                .andReturn().getResponse().getHeader("Location");
        assertThat(location).startsWith("/recommends/ask?")
                .contains("purpose=CODING", "minRam=32", "must=ram")
                .doesNotContain("코딩용 32gb");

        String budgetCard = mvc.perform(get(URI.create(location)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(budgetCard).contains("예산은 얼마까지 괜찮으세요?",
                "name=\"minRam\" value=\"32\"", "name=\"must\" value=\"ram\"");

        String carryCard = mvc.perform(get("/recommends/ask")
                        .param("purpose", "CODING")
                        .param("minRam", "32")
                        .param("must", "ram")
                        .param("budget", "1200000"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(carryCard).contains("얼마나 들고 다니세요?",
                "name=\"minRam\" value=\"32\"", "name=\"must\" value=\"ram\"");

        String osCard = mvc.perform(get("/recommends/ask")
                        .param("purpose", "CODING")
                        .param("minRam", "32")
                        .param("must", "ram")
                        .param("budget", "1200000")
                        .param("carry", "SOMETIMES"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(osCard).contains("어떤 노트북이 좋으세요?",
                "name=\"minRam\" value=\"32\"", "name=\"must\" value=\"ram\"");

        String resultLocation = mvc.perform(get("/recommends/ask")
                        .param("purpose", "CODING")
                        .param("minRam", "32")
                        .param("must", "ram")
                        .param("budget", "1200000")
                        .param("carry", "SOMETIMES")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isSeeOther())
                .andReturn().getResponse().getHeader("Location");
        assertThat(resultLocation).startsWith("/recommends/result?")
                .contains("purpose=CODING", "budget=1200000", "carry=SOMETIMES",
                        "os=WINDOWS_PREINSTALLED", "minRam=32", "must=ram")
                .doesNotContain("askTotal");

        String result = mvc.perform(get(URI.create(resultLocation)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(result).contains("추천 결과", "코딩")
                .doesNotContain("코딩용 32gb");
    }

    @Test
    void aiMissingAllFourAsksCardsInOrderThenRedirectsToResult() throws Exception {
        when(interpreter.interpret(eq("아무 조건도 없는 문장"), any())).thenReturn(ai(
                null, null, List.of(), null, List.of()));

        String location = mvc.perform(post("/recommends/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", "아무 조건도 없는 문장"))
                .andExpect(status().isSeeOther())
                .andReturn().getResponse().getHeader("Location");
        assertThat(location).startsWith("/recommends/ask?")
                .doesNotContain("from=text", "ask=", "아무 조건");
        verify(insights, times(1)).record(eq(InsightEvent.INTERPRET_AI), eq(""), isNull(), any());

        String first = mvc.perform(get(URI.create(location)))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"))
                .andReturn().getResponse().getContentAsString();
        assertThat(first).contains("주로 무엇을 하세요?", "1 / 4", "문서·강의", "CAD·3D",
                        "name=\"robots\" content=\"noindex,nofollow\"")
                .doesNotContain("아무 조건도 없는 문장");

        String second = mvc.perform(get("/recommends/ask")
                        .param("purpose", "DOCUMENT")
                        .param("askTotal", "4"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(second).contains("예산은 얼마까지 괜찮으세요?", "2 / 4", "80만원", "300만원", "확인");

        String third = mvc.perform(get("/recommends/ask")
                        .param("purpose", "DOCUMENT")
                        .param("budget", "1200000")
                        .param("askTotal", "4"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(third).contains("얼마나 들고 다니세요?", "3 / 4", "매일 들고 다녀요");

        String fourth = mvc.perform(get("/recommends/ask")
                        .param("purpose", "DOCUMENT")
                        .param("budget", "1200000")
                        .param("carry", "DAILY")
                        .param("askTotal", "4"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(fourth).contains("어떤 노트북이 좋으세요?", "4 / 4", "윈도우 노트북", "맥북",
                "둘 다 괜찮아요", "윈도우를 따로 사서 설치할게요");

        MvcResult resultRedirect = mvc.perform(get("/recommends/ask")
                        .param("purpose", "DOCUMENT")
                        .param("budget", "1200000")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED")
                        .param("askTotal", "4"))
                .andExpect(status().isSeeOther())
                .andReturn();
        String resultLocation = resultRedirect.getResponse().getHeader("Location");
        assertThat(resultLocation).startsWith("/recommends/result?")
                .contains("purpose=DOCUMENT", "budget=1200000", "carry=DAILY", "os=WINDOWS_PREINSTALLED")
                .doesNotContain("askTotal", "from=text");
        verify(insights, times(1)).record(eq(InsightEvent.INTERPRET_AI), eq(""), isNull(), any());
        verify(insights, never()).record(eq(InsightEvent.RESULT_SHOWN), any(), any(), any());

        String result = mvc.perform(get(URI.create(resultLocation)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(result).contains("추천 결과", "문서·강의");
        verify(insights, times(1)).record(eq(InsightEvent.RESULT_SHOWN), eq("A"), any(), any());
    }

    @Test
    void aiMissingOneQuestionShowsNoProgressAndTwoQuestionsShowsProgress() throws Exception {
        when(interpreter.interpret(eq("예산만 없어요"), any())).thenReturn(ai(
                null, Purpose.DOCUMENT, List.of(), Carry.DAILY, List.of(OsChoice.WINDOWS_PREINSTALLED)));
        String oneLocation = mvc.perform(post("/recommends/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", "예산만 없어요"))
                .andExpect(status().isSeeOther())
                .andReturn().getResponse().getHeader("Location");
        assertThat(oneLocation).startsWith("/recommends/ask?");
        String oneHtml = mvc.perform(get(URI.create(oneLocation)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(oneHtml).contains("예산은 얼마까지 괜찮으세요?", "card-budget", "확인")
                .doesNotContain("card-progress", "1 / 1");

        when(interpreter.interpret(eq("휴대와 운영체제만 없어요"), any())).thenReturn(ai(
                1_200_000, Purpose.DOCUMENT, List.of(), null, List.of()));
        String twoLocation = mvc.perform(post("/recommends/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", "휴대와 운영체제만 없어요"))
                .andExpect(status().isSeeOther())
                .andReturn().getResponse().getHeader("Location");
        String twoHtml = mvc.perform(get(URI.create(twoLocation)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(twoHtml).contains("얼마나 들고 다니세요?", "1 / 2");
        String secondHtml = mvc.perform(get("/recommends/ask")
                        .param("purpose", "DOCUMENT")
                        .param("budget", "1200000")
                        .param("carry", "SOMETIMES")
                        .param("askTotal", "2"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(secondHtml).contains("어떤 노트북이 좋으세요?", "2 / 2", "맥북");
    }

    @Test
    void invalidCardValuesReaskThatQuestionAndPreserveValidConditions() throws Exception {
        String invalidPurpose = mvc.perform(get("/recommends/ask")
                        .param("purpose", "NOT_A_PURPOSE")
                        .param("budget", "1200000")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(invalidPurpose).contains("주로 무엇을 하세요?", "name=\"budget\" value=\"1200000\"")
                .doesNotContain("NOT_A_PURPOSE", "value=\"NOT_A_PURPOSE\"");

        String invalidBudget = mvc.perform(get("/recommends/ask")
                        .param("purpose", "DOCUMENT")
                        .param("budget", "not-a-number")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(invalidBudget).contains("예산은 얼마까지 괜찮으세요?", "name=\"purpose\" value=\"DOCUMENT\"",
                        "name=\"carry\" value=\"DAILY\"")
                .doesNotContain("not-a-number");

        String invalidCarry = mvc.perform(get("/recommends/ask")
                        .param("purpose", "DOCUMENT")
                        .param("budget", "1200000")
                        .param("carry", "SOMETIMES_LATER")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(invalidCarry).contains("얼마나 들고 다니세요?", "name=\"purpose\" value=\"DOCUMENT\"",
                        "name=\"budget\" value=\"1200000\"")
                .doesNotContain("SOMETIMES_LATER");

        String invalidOs = mvc.perform(get("/recommends/ask")
                        .param("purpose", "DOCUMENT")
                        .param("budget", "1200000")
                        .param("carry", "DAILY")
                        .param("os", "NOT_AN_OS"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(invalidOs).contains("어떤 노트북이 좋으세요?", "name=\"purpose\" value=\"DOCUMENT\"",
                        "name=\"carry\" value=\"DAILY\"")
                .doesNotContain("NOT_AN_OS");

        String fixed = mvc.perform(get("/recommends/ask")
                        .param("purpose", "DOCUMENT")
                        .param("budget", "1200000")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED")
                        .param("askTotal", "1"))
                .andExpect(status().isSeeOther())
                .andReturn().getResponse().getHeader("Location");
        assertThat(fixed).startsWith("/recommends/result?")
                .contains("budget=1200000", "purpose=DOCUMENT", "carry=DAILY");
    }

    @Test
    void rulesFallbackStillUsesFullConfirmationFormAndRecordsRulesOnce() throws Exception {
        when(interpreter.interpret(eq("규칙 해석 문장"), any())).thenReturn(new InterpretedNeeds(
                1_200_000, Purpose.DOCUMENT, List.of(), Carry.DAILY,
                List.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED,
                null, null, null, null, null, null, Set.of(),
                List.of(Question.OS), Source.RULES));
        String location = mvc.perform(post("/recommends/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", "규칙 해석 문장"))
                .andExpect(status().isSeeOther())
                .andReturn().getResponse().getHeader("Location");
        assertThat(location).startsWith("/recommends?")
                .contains("from=text", "ask=OS", "budget=1200000", "purpose=DOCUMENT", "carry=DAILY")
                .doesNotContain("규칙 해석 문장");
        String html = mvc.perform(get(URI.create(location)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("이렇게 이해했어요", "운영체제부터 알려 주세요", "ask-jump");
        verify(insights, times(1)).record(eq(InsightEvent.INTERPRET_RULES), eq(""), isNull(), any());
        verify(insights, never()).record(eq(InsightEvent.RESULT_SHOWN), any(), any(), any());

        mvc.perform(get("/recommends/result")
                        .param("budget", "1200000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk());
        verify(insights, times(1)).record(eq(InsightEvent.RESULT_SHOWN), eq("A"), any(), any());
        verify(insights, times(2)).record(any(), any(), any(), any());
    }

    @Test
    void cardFlowPreservesAiConditionsAndResultEditFormPrefillsAllOfThem() throws Exception {
        when(interpreter.interpret(eq("고급 조건만 적은 문장"), any())).thenReturn(new InterpretedNeeds(
                1_500_000, null, List.of(Purpose.VIDEO_EDIT), Carry.SOMETIMES,
                List.of(OsChoice.WINDOWS_PREINSTALLED), true, Priority.PORTABILITY,
                1.6, 16, true, 512, null, null,
                Set.of("weight", "ram"), List.of(Question.PURPOSE), Source.AI));

        String cardLocation = mvc.perform(post("/recommends/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", "고급 조건만 적은 문장"))
                .andExpect(status().isSeeOther())
                .andReturn().getResponse().getHeader("Location");
        assertThat(cardLocation).startsWith("/recommends/ask?")
                .contains("budget=1500000", "carry=SOMETIMES", "os=WINDOWS_PREINSTALLED",
                        "also=VIDEO_EDIT", "license=true", "priority=PORTABILITY",
                        "maxWeight=1.6", "minRam=16", "ramUpgrade=true", "minStorage=512",
                        "must=weight", "must=ram")
                .doesNotContain("purpose=PHOTO_DESIGN", "고급 조건");

        String cardHtml = mvc.perform(get(URI.create(cardLocation)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(cardHtml).contains("주로 무엇을 하세요?",
                "name=\"budget\" value=\"1500000\"",
                "name=\"also\" value=\"VIDEO_EDIT\"",
                "name=\"carry\" value=\"SOMETIMES\"",
                "name=\"os\" value=\"WINDOWS_PREINSTALLED\"",
                "name=\"license\" value=\"true\"",
                "name=\"priority\" value=\"PORTABILITY\"",
                "name=\"maxWeight\" value=\"1.6\"",
                "name=\"minRam\" value=\"16\"",
                "name=\"ramUpgrade\" value=\"true\"",
                "name=\"minStorage\" value=\"512\"",
                "name=\"must\" value=\"weight\"",
                "name=\"must\" value=\"ram\"")
                .doesNotContain("고급 조건만 적은 문장");

        String resultLocation = mvc.perform(get("/recommends/ask")
                        .param("budget", "1500000")
                        .param("also", "VIDEO_EDIT")
                        .param("carry", "SOMETIMES")
                        .param("os", "WINDOWS_PREINSTALLED")
                        .param("license", "true")
                        .param("priority", "PORTABILITY")
                        .param("maxWeight", "1.6")
                        .param("minRam", "16")
                        .param("ramUpgrade", "true")
                        .param("minStorage", "512")
                        .param("must", "weight")
                        .param("must", "ram")
                        .param("purpose", "DOCUMENT"))
                .andExpect(status().isSeeOther())
                .andReturn().getResponse().getHeader("Location");
        assertThat(resultLocation).startsWith("/recommends/result?")
                .contains("budget=1500000", "purpose=DOCUMENT", "also=VIDEO_EDIT",
                        "carry=SOMETIMES", "os=WINDOWS_PREINSTALLED", "license=true",
                        "priority=PORTABILITY", "maxWeight=1.6", "minRam=16",
                        "ramUpgrade=true", "minStorage=512", "must=weight", "must=ram")
                .doesNotContain("askTotal", "고급 조건");

        String resultHtml = mvc.perform(get(URI.create(resultLocation)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(resultHtml).contains("추천 결과",
                "문서·강의, 영상 편집 · 가끔 휴대 · 150만원 · 윈도우", "조건 바꾸기");
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("href=\"(/recommends\\?[^\"]+)\"")
                .matcher(resultHtml);
        assertThat(matcher.find()).isTrue();
        String editUrl = org.springframework.web.util.HtmlUtils.htmlUnescape(matcher.group(1));
        assertThat(editUrl).contains("budget=1500000", "purpose=DOCUMENT", "also=VIDEO_EDIT",
                "carry=SOMETIMES", "os=WINDOWS_PREINSTALLED", "license=true",
                "priority=PORTABILITY", "maxWeight=1.6", "minRam=16",
                "ramUpgrade=true", "minStorage=512", "must=weight", "must=ram");

        String editHtml = mvc.perform(get(URI.create(editUrl)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(editHtml).contains("노트북 조건을 골라 주세요")
                .containsPattern("id=\"budget\" name=\"budget\"[^>]*value=\"150\"")
                .containsPattern("name=\"purpose\" value=\"DOCUMENT\"\\s+required checked=\"checked\"")
                .containsPattern("name=\"also\" value=\"VIDEO_EDIT\"\\s+data-also-input checked=\"checked\"")
                .containsPattern("name=\"carry\" value=\"SOMETIMES\"\\s+required checked=\"checked\"")
                .contains("name=\"os\" value=\"WINDOWS_PREINSTALLED\" checked=\"checked\"")
                .contains("name=\"license\" value=\"true\" checked=\"checked\"")
                .containsPattern("id=\"maxWeight\" name=\"maxWeight\"[^>]*value=\"1.6\"")
                .contains("name=\"minRam\" type=\"number\" min=\"1\" max=\"2048\" inputmode=\"numeric\" value=\"16\"")
                .contains("<option value=\"true\" selected=\"selected\">")
                .contains("name=\"minStorage\" type=\"number\" min=\"1\" max=\"131072\" inputmode=\"numeric\" value=\"512\"")
                .containsPattern("name=\"must\" value=\"weight\"\\s+aria-label=\"최대 무게 꼭 필요해요\" checked=\"checked\"")
                .containsPattern("name=\"must\" value=\"ram\"\\s+aria-label=\"최소 메모리 꼭 필요해요\" checked=\"checked\"")
                .doesNotContainPattern("name=\"must\" value=\"storage\"\\s+aria-label=[^>]*checked")
                .containsPattern("<option value=\"PORTABILITY\"\\s+selected=\"selected\">");
        verify(insights, times(1)).record(eq(InsightEvent.RESULT_SHOWN), eq("A"), any(), any());
    }

    private static InterpretedNeeds ai(Integer budget, Purpose purpose, List<Purpose> secondary,
                                       Carry carry, List<OsChoice> os) {
        List<Question> questions = new java.util.ArrayList<>();
        if (purpose == null) questions.add(Question.PURPOSE);
        if (budget == null) questions.add(Question.BUDGET);
        if (carry == null) questions.add(Question.CARRY);
        if (os == null || os.isEmpty()) questions.add(Question.OS);
        return new InterpretedNeeds(budget, purpose, secondary, carry, os, false, Priority.BALANCED,
                null, null, null, null, null, null, Set.of(), questions, Source.AI);
    }

    private void create(String name, int price, int ram, int storage, double weight) {
        CatalogLaptop laptop = catalog.create(new CatalogInput(
                name,
                "https://link.coupang.com/a/sentence-" + name.hashCode() + "-" + System.nanoTime(),
                price,
                "https://example.com/sentence.jpg",
                "Core Ultra 7 255H",
                ram,
                storage,
                weight,
                "RTX 5060",
                null,
                14,
                "Windows 11 Home",
                "https://www.coupang.com/vp/products/777?itemId=4&vendorItemId=5"));
        assertThat(laptop.id()).isPositive();
    }
}
