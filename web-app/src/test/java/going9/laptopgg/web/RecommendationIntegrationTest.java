package going9.laptopgg.web;

import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.web.view.ComparePageModel;
import going9.laptopgg.web.view.ConditionAdjustmentView;
import going9.laptopgg.web.view.RecommendationPickView;
import going9.laptopgg.web.view.RecommendationResultPageModel;
import going9.laptopgg.web.view.RelaxationSuggestionView;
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
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "LAPTOPGG_AFFILIATE_ONLY=true",
        "spring.datasource.url=jdbc:h2:mem:recommendation-flow;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RecommendationIntegrationTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private InsightRecorder insightRecorder;

    private long aId;
    private long bId;
    private long heldId;

    @BeforeEach
    void fixtures() {
        jdbc.update("delete from laptop_spec_evidence");
        jdbc.update("delete from laptop_offer_price_history");
        jdbc.update("delete from comment");
        jdbc.update("delete from laptop");
        aId = insertLaptop("A 노트북", 700_000, "i5-1334U", "Intel Graphics", 16, 256, 14, 1.2,
                "Windows 11 Home", "AVAILABLE", "FAM-A", true, null);
        bId = insertLaptop("B 노트북", 900_000, "i5-1334U", "Intel Graphics", 32, 512, 16, 1.4,
                "Windows 11 Home", "AVAILABLE", "FAM-B", true, null);
        heldId = insertLaptop("보류 노트북", 600_000, "Core Ultra 5 125H", "Intel Graphics", 16, 512, 14, 1.3,
                "Windows 11 Home", "HELD", "FAM-C", true, null);
    }

    @Test
    void resultPageShowsAAndBWithReasonsDifferencesAndComputedAdjustments() throws Exception {
        MvcResult result = mvc.perform(get("/recommends/result")
                        .param("budget", "950000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("noindex,nofollow")))
                .andReturn();
        RecommendationResultPageModel page = (RecommendationResultPageModel) result.getModelAndView()
                .getModel().get("result");
        assertThat(page.errors()).isEmpty();
        RecommendationPickView a = page.a();
        RecommendationPickView b = page.b();
        assertThat(a.name()).isEqualTo("B 노트북");
        assertThat(a.id()).isEqualTo(bId);
        assertThat(a.totalCostWon()).isEqualTo(900_000L);
        assertThat(b.name()).isEqualTo("A 노트북");
        assertThat(b.id()).isEqualTo(aId);
        assertThat(b.totalCostWon()).isEqualTo(700_000L);
        assertThat(a.reasons()).isNotEmpty()
                .hasSizeLessThanOrEqualTo(3)
                .noneMatch(note -> note.code().equals("PRIMARY_FIT_OK")
                        || note.code().equals("SECONDARY_FIT_OK")
                        || note.code().equals("OS_INCLUDED"));
        assertThat(page.selectedPurposes()).containsExactly("DOCUMENT");
        assertThat(page.aBadge()).isEqualTo("A 가장 잘 맞는 추천");
        assertThat(page.bBadge()).isEqualTo("B 더 저렴한 선택");
        assertThat(page.adjustments()).extracting(ConditionAdjustmentView::key)
                .contains("lower-budget", "lighter");
        assertThat(page.conditionLine()).isEqualTo("문서·강의 · 거의 집에서 · 95만원 · 윈도우")
                .doesNotContain("최대", "포함");
        assertThat(page.differenceBand()).isNotNull();
        assertThat(page.differenceBand().extraCostLabel()).isEqualTo("B는 200,000원 아끼는 대신");
        assertThat(page.differenceBand().advice()).isEqualTo("가격을 아끼려면 B, 아니면 A가 맞아요.");
        assertThat(page.differenceBand().better()).contains("무게 1.4 → 1.2kg");
        assertThat(page.differenceBand().worse()).contains("RAM 32 → 16GB", "저장 512 → 256GB");
        String documentFit = page.a().fits().stream()
                .filter(fit -> fit.purpose().equals("DOCUMENT"))
                .map(fit -> fit.choiceLabel() + " " + fit.fitLabel())
                .findFirst().orElseThrow();
        String html = result.getResponse().getContentAsString();
        assertThat(html).contains("추천 결과", "조건 바꾸기", "문서·강의 · 거의 집에서 · 95만원 · 윈도우",
                        "A 가장 잘 맞는 추천", "B 더 저렴한 선택", documentFit, "쿠팡에서 가격 보기", "자세히 보기",
                        "rel=\"nofollow sponsored noopener\"", "target=\"_blank\"",
                        "이 사이트는 쿠팡 파트너스 활동의 일환으로", "A 노트북", "B 노트북",
                        "B는 200,000원 아끼는 대신", "좋아져요", "나빠져요")
                .doesNotContain("추천 A", "추천 B", "조건 조정",
                        "좋아지는 점", "나빠지는 점",
                        "윈도우가 포함되어 있어 바로 사용할 수 있어요");
        verify(insightRecorder).record(eq(InsightEvent.RESULT_SHOWN), eq("A"), eq(bId), any());
    }

    @Test
    void resultPageWithoutAlternativeShowsOneLineInsteadOfDeltaBand() throws Exception {
        String html = mvc.perform(get("/recommends/result")
                        .param("budget", "700000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("추천 결과", "가장 잘 맞는 추천")
                .doesNotContain("더 비싼 제품을 권할 뚜렷한 이유를 찾지 못했어요.",
                        "delta-band", "좋아져요", "나빠져요");
    }

    @Test
    void selfInstallAndRaiseBudgetSuggestionLinkProducesResultAndApiExposesKind() throws Exception {
        long windowsId = insertLaptop("윈도우 영상 노트북", 1_300_000, "255H", "RTX5060", 32, 1024, 14, 1.6,
                "Windows 11 Home", "AVAILABLE", "FAM-VID-W", true, null);
        long freedosId = insertLaptop("프리도스 영상 노트북", 1_100_000, "255H", "RTX3050", 16, 512, 14, 1.6,
                "freedos", "AVAILABLE", "FAM-VID-F", true, null);

        MvcResult result = mvc.perform(get("/recommends/result")
                        .param("budget", "1000000")
                        .param("purpose", "VIDEO_EDIT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn();
        RecommendationResultPageModel page = (RecommendationResultPageModel) result.getModelAndView()
                .getModel().get("result");
        assertThat(page.a()).isNull();
        assertThat(page.relaxations()).isEmpty();
        assertThat(page.proposals()).hasSize(2);
        RecommendationResultPageModel.RelaxationCardView budgetCard = page.proposals().get(0);
        RecommendationResultPageModel.RelaxationCardView combinedCard = page.proposals().get(1);
        assertThat(budgetCard.badge()).isEqualTo("예산 1,300,000원이면");
        assertThat(budgetCard.slot()).isEqualTo("A");
        assertThat(budgetCard.pick().id()).isEqualTo(windowsId);
        assertThat(combinedCard.badge()).isEqualTo("직접 설치하고 예산 1,100,000원이면");
        assertThat(combinedCard.slot()).isEqualTo("B");
        assertThat(combinedCard.pick().id()).isEqualTo(freedosId);
        assertThat(combinedCard.resultUrl())
                .contains("budget=1100000", "os=WINDOWS_PREINSTALLED", "os=WINDOWS_SELF_INSTALL");
        String noResultHtml = result.getResponse().getContentAsString();
        assertThat(noResultHtml)
                .contains("딱 맞는 제품은 없지만, 이건 어때요?",
                        "예산 1,300,000원이면", "직접 설치하고 예산 1,100,000원이면",
                        "이 조건으로 추천 보기", "쿠팡에서 가격 보기",
                        "data-track-slot=\"A\"", "data-track-slot=\"B\"",
                        "이 사이트는 쿠팡 파트너스 활동의 일환으로")
                .doesNotContain("그래도 맞는 제품이 없어요",
                        "윈도우를 직접 설치하면 1,100,000원부터 있어요. 윈도우 구입비는 별도예요.",
                        "조건에 맞는 제품을 찾지 못했어요");

        MvcResult followed = mvc.perform(get(java.net.URI.create(combinedCard.resultUrl())))
                .andExpect(status().isOk())
                .andReturn();
        RecommendationResultPageModel followedPage = (RecommendationResultPageModel) followed
                .getModelAndView().getModel().get("result");
        assertThat(followedPage.a()).isNotNull();
        assertThat(followedPage.a().id()).isEqualTo(freedosId);
        assertThat(followedPage.a().name()).isEqualTo("프리도스 영상 노트북");
        assertThat(followedPage.a().totalCostWon()).isEqualTo(1_100_000L);
        assertThat(followed.getResponse().getContentAsString()).contains("프리도스 영상 노트북");

        String api = mvc.perform(get("/api/recommendations")
                        .param("budget", "1000000")
                        .param("purpose", "VIDEO_EDIT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.relaxations[0].kind").value("RAISE_BUDGET"))
                .andExpect(jsonPath("$.relaxations[1].kind")
                        .value("ALLOW_SELF_INSTALL_AND_RAISE_BUDGET"))
                .andExpect(jsonPath("$.relaxations[1].value").value("1100000"))
                .andExpect(jsonPath("$.relaxations[1].exampleLaptopId").value(freedosId))
                .andExpect(jsonPath("$.relaxations[1].exampleTotalCostWon").value(1_100_000))
                .andReturn().getResponse().getContentAsString();
        assertThat(api).contains("ALLOW_SELF_INSTALL_AND_RAISE_BUDGET",
                "budget=1100000", "WINDOWS_SELF_INSTALL");
        assertThat(windowsId).isNotEqualTo(freedosId);
    }

    @Test
    void resultPageExplainsNoResultWithRelaxationUrls() throws Exception {
        MvcResult result = mvc.perform(get("/recommends/result")
                        .param("budget", "100000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn();
        RecommendationResultPageModel page = (RecommendationResultPageModel) result.getModelAndView()
                .getModel().get("result");
        assertThat(page.a()).isNull();
        assertThat(page.noResultReasons()).isNotEmpty()
                .anyMatch(reason -> reason.code().equals("OVER_BUDGET"));
        assertThat(page.relaxations()).isEmpty();
        assertThat(page.proposals()).hasSize(1);
        RecommendationResultPageModel.RelaxationCardView card = page.proposals().get(0);
        assertThat(card.badge()).isEqualTo("예산 700,000원이면");
        assertThat(card.slot()).isEqualTo("A");
        assertThat(card.pick().id()).isEqualTo(aId);
        assertThat(card.resultUrl()).contains("/recommends/result?").contains("budget=700000");
        assertThat(page.noResultReasons()).hasSizeLessThanOrEqualTo(3);
        assertThat(page.noResultReasons()).extracting(reason -> reason.count())
                .isSortedAccordingTo(java.util.Comparator.reverseOrder());
        assertThat(page.showsAffiliateNote()).isTrue();
        String html = result.getResponse().getContentAsString();
        assertThat(html).contains("딱 맞는 제품은 없지만, 이건 어때요?", "예산 700,000원이면",
                        "이 조건으로 추천 보기", "노트북 도감 보기", "예산을 넘어요",
                        "이 사이트는 쿠팡 파트너스 활동의 일환으로", "pick-proposal-1")
                .doesNotContain("추천할 상품이 없어요", "조건에 맞는 제품을 찾지 못했어요");
        verify(insightRecorder).record(eq(InsightEvent.RESULT_EMPTY), eq(""), isNull(), any());
    }

    @Test
    void noResultWithoutRelaxationsKeepsTheExistingEmptyScreen() throws Exception {
        jdbc.update("delete from laptop");
        MvcResult result = mvc.perform(get("/recommends/result")
                        .param("budget", "100000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn();
        RecommendationResultPageModel page = (RecommendationResultPageModel) result.getModelAndView()
                .getModel().get("result");
        assertThat(page.a()).isNull();
        assertThat(page.proposals()).isEmpty();
        assertThat(page.relaxations()).isEmpty();
        String html = result.getResponse().getContentAsString();
        assertThat(html).contains("조건에 맞는 제품을 찾지 못했어요", "노트북 도감 보기")
                .doesNotContain("딱 맞는 제품은 없지만, 이건 어때요?", "pick-proposal", "이 조건으로 추천 보기");
    }

    @Test
    void formRendersNewQueryNamesAndIssues303FromLegacyPost() throws Exception {
        String html = mvc.perform(get("/recommends")
                        .param("budget", "1234567")
                        .param("maxWeight", "1.4")
                        .param("must", "weight")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("name=\"budget\"", "name=\"purpose\"", "name=\"also\"", "name=\"carry\"",
                "name=\"os\"", "name=\"license\"", "name=\"priority\"", "name=\"charger\"",
                "name=\"maxWeight\"", "name=\"minRam\"", "name=\"ramUpgrade\"", "name=\"minStorage\"",
                "name=\"minScreen\"", "name=\"maxScreen\"", "name=\"must\"", "value=\"123.4567\"");
        assertThat(html).doesNotContain("laptopRecommendationRequest.");
        assertThat(html.indexOf("id=\"field-purpose\""))
                .isLessThan(html.indexOf("함께 하는 일 (3개까지)"));
        assertThat(html.indexOf("함께 하는 일 (3개까지)"))
                .isLessThan(html.indexOf("id=\"field-carry\""));
        assertThat(html.indexOf("id=\"field-carry\""))
                .isLessThan(html.indexOf("id=\"field-budget\""));
        assertThat(html.indexOf("id=\"field-budget\""))
                .isLessThan(html.indexOf("id=\"field-os\""));
        assertThat(html.indexOf("id=\"field-os\""))
                .isLessThan(html.indexOf("조건 더 정하기"));
        assertThat(html).contains("윈도우를 따로 사서 설치할게요")
                .doesNotContain("윈도우를 직접 설치할 수 있어요", "과제, 인강, 사무처럼", "3개까지 고를 수 있어요",
                        "꼭 필요해요를 체크하지 않은 조건은");

        mvc.perform(post("/recommends")
                        .param("budget", "950000")
                        .param("useCase", "OFFICE_STUDY")
                        .param("maxWeightKg", "2.0")
                        .param("screenSizes", "14", "16"))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("/recommends/result?"),
                        org.hamcrest.Matchers.containsString("budget=950000"),
                        org.hamcrest.Matchers.containsString("useCase=OFFICE_STUDY"))));
    }

    @Test
    void formMustCheckboxesDefaultOnForEmptyValuesAndValueWithoutMustStaysOff() throws Exception {
        String fresh = mvc.perform(get("/recommends"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        for (String field : List.of("weight", "ram", "storage", "screen")) {
            assertThat(checkboxChecked(fresh, field)).as(field).isTrue();
        }
        assertThat(checkboxChecked(fresh, "ramUpgrade")).isFalse();
        assertThat(fresh).doesNotContainPattern("<details class=\"more-conditions\"[^>]*\\bopen\\b");

        String ramOnly = mvc.perform(get("/recommends")
                        .param("budget", "120")
                        .param("purpose", "CODING")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED")
                        .param("minRam", "32"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(checkboxChecked(ramOnly, "ram")).isFalse();
        for (String field : List.of("weight", "storage", "screen")) {
            assertThat(checkboxChecked(ramOnly, field)).as(field).isTrue();
        }
        assertThat(ramOnly).containsPattern("<details class=\"more-conditions\"[^>]*\\bopen\\b");

        String emptyMust = mvc.perform(get("/recommends")
                        .param("budget", "120")
                        .param("purpose", "CODING")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED")
                        .param("must", "ram"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(emptyMust).doesNotContainPattern("<details class=\"more-conditions\"[^>]*\\bopen\\b");

        MvcResult blank = mvc.perform(get("/recommends/result")
                        .param("budget", "150")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "SOMETIMES")
                        .param("os", "WINDOWS_PREINSTALLED")
                        .param("must", "weight", "ram", "storage", "screen"))
                .andExpect(status().isOk())
                .andReturn();
        NeedsForm form = (NeedsForm) blank.getModelAndView().getModel().get("needsForm");
        assertThat(form.toQueryParams()).doesNotContainKey("must");
        assertThat(form.toBuyerNeeds().required().maxWeightKg()).isNull();
        assertThat(form.toBuyerNeeds().required().minRamGb()).isNull();
        assertThat(form.toBuyerNeeds().required().minStorageGb()).isNull();
        assertThat(form.toBuyerNeeds().required().minScreenInch()).isNull();
        assertThat(form.toBuyerNeeds().preferred().maxWeightKg()).isNull();
        assertThat(form.toBuyerNeeds().preferred().minRamGb()).isNull();
        assertThat(form.toBuyerNeeds().preferred().minStorageGb()).isNull();
        assertThat(form.toBuyerNeeds().preferred().minScreenInch()).isNull();
    }

    private static boolean checkboxChecked(String html, String value) {
        var matcher = java.util.regex.Pattern
                .compile("name=\"must\" value=\"" + value + "\"[^>]*>")
                .matcher(html);
        return matcher.find() && matcher.group().contains("checked=\"checked\"");
    }

    @Test
    void legacyGetQueryIsTranslatedAndReturnsRecommendation() throws Exception {
        MvcResult result = mvc.perform(get("/recommends/result")
                        .param("budget", "950000")
                        .param("useCase", "OFFICE_STUDY")
                        .param("maxWeightKg", "2.0")
                        .param("screenSizes", "14", "16")
                        .param("carry", "HOME"))
                .andExpect(status().isOk())
                .andReturn();
        RecommendationResultPageModel page = (RecommendationResultPageModel) result.getModelAndView()
                .getModel().get("result");
        assertThat(page.errors()).isEmpty();
        assertThat(page.a()).isNotNull();
        assertThat(page.conditionLine()).contains("문서·강의");
    }

    @Test
    void invalidConditionsShowReasonsOnScreen() throws Exception {
        String html = mvc.perform(get("/recommends/result").param("budget", "0").param("purpose", "NOPE"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("role=\"alert\"", "예산은 0원보다 커야 해요");
    }

    @Test
    void getRecommendationsApiReturnsOwnRecordsAndOnlyEligibleAffiliateUrls() throws Exception {
        String json = mvc.perform(get("/api/recommendations")
                        .param("budget", "950000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendations[0].id").value(bId))
                .andExpect(jsonPath("$.recommendations[0].affiliateUrl")
                        .value("https://link.coupang.com/a/b"))
                .andExpect(jsonPath("$.recommendations[1].id").value(aId))
                .andExpect(jsonPath("$.recommendations[0].score")
                        .value(org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.greaterThan(0.0),
                                org.hamcrest.Matchers.lessThan(100.0))))
                .andExpect(jsonPath("$.recommendations[0].reasons[0].code").exists())
                .andExpect(jsonPath("$.primaryPurpose").value("DOCUMENT"))
                .andReturn().getResponse().getContentAsString();
        assertThat(json).doesNotContain("recommendationReason", "evaluated", "economical");
    }

    @Test
    void publicGetQueriesDropControlCharactersAndBoundLengths() throws Exception {
        MvcResult directory = mvc.perform(get("/laptops")
                        .param("q", "A\u0000" + "x".repeat(150)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(directory.getModelAndView().getModel().get("q"))
                .isEqualTo("A" + "x".repeat(99));
    }

    @Test
    void displaySurfacesPrefixCpuManufacturerAndNormalizeOsWithoutChangingApiValues() throws Exception {
        jdbc.update("update laptop set cpu='340', cpu_manufacturer='AMD', os='윈도우11홈' where id = ?", aId);
        jdbc.update("update laptop set cpu='356H', cpu_manufacturer='인텔', os='윈도우 11 홈' where id = ?", bId);

        String directory = mvc.perform(get("/laptops"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(directory).contains("AMD 340");

        String detail = mvc.perform(get("/laptops/" + aId))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(detail).contains("AMD 340");

        MvcResult result = mvc.perform(get("/recommends/result")
                        .param("budget", "950000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn();
        String resultHtml = result.getResponse().getContentAsString();
        assertThat(resultHtml).contains("AMD 340", "356H")
                .doesNotContain("인텔 356H", "AMD 340 → 인텔 356H");

        MvcResult compare = mvc.perform(get("/compare")
                        .param("ids", String.valueOf(aId))
                        .param("ids", String.valueOf(bId)))
                .andExpect(status().isOk())
                .andReturn();
        ComparePageModel page = (ComparePageModel) compare.getModelAndView().getModel().get("comparePage");
        ComparePageModel.CompareRow cpuRow = page.rows().stream()
                .filter(row -> "CPU".equals(row.label())).findFirst().orElseThrow();
        assertThat(cpuRow.cells()).extracting(ComparePageModel.CompareCell::value)
                .containsExactly("340", "356H");
        assertThat(cpuRow.cells()).extracting(ComparePageModel.CompareCell::standing)
                .containsExactly(ComparePageModel.Standing.LOSE, ComparePageModel.Standing.WIN);
        ComparePageModel.CompareRow gpuRow = page.rows().stream()
                .filter(row -> "그래픽".equals(row.label())).findFirst().orElseThrow();
        assertThat(gpuRow.cells()).extracting(ComparePageModel.CompareCell::value)
                .containsExactly("Intel Graphics", "Intel Graphics");
        ComparePageModel.CompareRow osRow = page.rows().stream()
                .filter(row -> "운영체제".equals(row.label())).findFirst().orElseThrow();
        assertThat(osRow.cells()).extracting(ComparePageModel.CompareCell::value)
                .containsExactly("윈도우 11 홈", "윈도우 11 홈");
        assertThat(osRow.cells()).allMatch(cell -> cell.standing() == ComparePageModel.Standing.NONE);
        String compareHtml = compare.getResponse().getContentAsString();
        assertThat(compareHtml).contains("340", "356H", "class=\"win\"", "class=\"lose\"")
                .doesNotContain("AMD 340 → 인텔 356H", "첫 번째 제품과 비교하면", "와의 차이");

        String apiDetail = mvc.perform(get("/api/laptops").param("id", String.valueOf(aId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(apiDetail).contains("\"cpu\":\"340\"").doesNotContain("AMD 340");
    }

    @Test
    void freedosCatalogCardAndMixedCompareMarkSalePriceBasisWithoutTotalCostClaim() throws Exception {
        jdbc.update("update laptop set os = 'freedos' where id = ?", aId);
        String catalogHtml = mvc.perform(get("/laptops").param("q", "노트북"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(catalogHtml).contains("윈도우 직접 설치 필요");
        assertThat(catalogHtml.split("윈도우 직접 설치 필요", -1).length - 1).isEqualTo(1);

        MvcResult compare = mvc.perform(get("/compare")
                        .param("ids", String.valueOf(aId))
                        .param("ids", String.valueOf(bId)))
                .andExpect(status().isOk())
                .andReturn();
        ComparePageModel page = (ComparePageModel) compare.getModelAndView().getModel().get("comparePage");
        assertThat(page.products()).extracting(ComparePageModel.CompareProductView::windowsCostSeparate)
                .containsExactly(true, false);
        ComparePageModel.CompareRow priceRow = page.rows().stream()
                .filter(row -> "가격".equals(row.label())).findFirst().orElseThrow();
        assertThat(priceRow.cells()).extracting(ComparePageModel.CompareCell::note)
                .containsExactly("윈도우 직접 설치 필요", null);
        assertThat(priceRow.cells()).allMatch(cell -> cell.standing() == ComparePageModel.Standing.NONE);
        String html = compare.getResponse().getContentAsString();
        assertThat(html)
                .doesNotContain("판매가 기준", "판매가가 20만원", "가격이 20만원", "총비용", "compare-summary")
                .contains("compare-table");
        assertThat(html.split("윈도우 직접 설치 필요", -1).length - 1).isEqualTo(2);
    }

    @Test
    void nonFreedosOsHasNoWindowsCostNoteOnCatalogCompareOrDetail() throws Exception {
        for (String os : List.of("Linux", "Windows 11 Home", "macOS Tahoe", "알 수 없음", "Windows 미포함")) {
            jdbc.update("update laptop set os = ? where id = ?", os, aId);
            String catalogHtml = mvc.perform(get("/laptops").param("q", "노트북"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(catalogHtml).as(os).doesNotContain("윈도우 직접 설치 필요");

            String compareHtml = mvc.perform(get("/compare")
                            .param("ids", String.valueOf(aId))
                            .param("ids", String.valueOf(bId)))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(compareHtml).as(os).doesNotContain("윈도우 직접 설치 필요");

            String detailHtml = mvc.perform(get("/laptops/" + aId))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(detailHtml).as(os).doesNotContain("윈도우 직접 설치 필요");
        }
    }

    @Test
    void freedosRecommendationUsesSalePriceLabelAndOmitsDuplicateWindowsCostUnknown() throws Exception {
        long freedosId = insertLaptop("프리도스 추천 노트북", 700_000, "338H", "Arc B370", 16, 512, 15, 1.7,
                "freedos", "AVAILABLE", "FAM-FREEDOS", true, null);
        String html = mvc.perform(get("/recommends/result")
                        .param("budget", "900000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_SELF_INSTALL"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("프리도스 추천 노트북", "판매가", "윈도우 직접 설치 필요", "총비용")
                .doesNotContain("확인 못 함");
        RecommendationResultPageModel page = (RecommendationResultPageModel) mvc.perform(get("/recommends/result")
                        .param("budget", "900000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_SELF_INSTALL"))
                .andReturn().getModelAndView().getModel().get("result");
        assertThat(page.b()).isNotNull();
        assertThat(page.b().id()).isEqualTo(freedosId);
        assertThat(page.b().windowsCostUnknown()).isTrue();
        assertThat(page.b().unknownSummary()).doesNotContain("윈도우 구입비");
    }

    @Test
    void directoryCompareAndSitemapUseNewEngineWithoutLeakingInternalMemo() throws Exception {
        mvc.perform(get("/laptops").param("category", "DOCUMENT").param("q", "A").param("sort", "price"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("A 노트북")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("B 노트북"))));
        String priceSorted = mvc.perform(get("/laptops").param("sort", "price"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(priceSorted).contains("보류 노트북", "A 노트북", "B 노트북");
        assertThat(priceSorted.indexOf("보류 노트북")).isLessThan(priceSorted.indexOf("A 노트북"));
        assertThat(priceSorted.indexOf("A 노트북")).isLessThan(priceSorted.indexOf("B 노트북"));
        mvc.perform(get("/laptops").param("category", "HEAVY_GAME"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("찾는 노트북이 도감에 없어요")));

        String compare = mvc.perform(get("/compare").param("ids", String.valueOf(aId))
                        .param("ids", String.valueOf(bId)))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("noindex,nofollow")))
                .andReturn().getResponse().getContentAsString();
        assertThat(compare).contains("A 노트북", "B 노트북", "compare-table")
                .doesNotContain("첫 번째 제품과 비교하면", "와의 차이", "compare-summary");
        mvc.perform(get("/compare").param("ids", String.valueOf(aId)))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("2~3개")));

        String detail = mvc.perform(get("/laptops/" + aId))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(detail).contains("A 노트북", "용도별 판정").doesNotContain("내부 메모");
        String publicApi = mvc.perform(get("/api/laptops").param("id", String.valueOf(aId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(publicApi).doesNotContain("내부 메모", "recommendationReason");
        String recommendations = mvc.perform(get("/api/recommendations")
                        .param("budget", "950000").param("purpose", "DOCUMENT").param("carry", "HOME"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(recommendations).doesNotContain("내부 메모", "recommendationReason");
        String sitemap = mvc.perform(get("/sitemap.xml")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(sitemap).contains("https://laptopgg.com/laptops")
                .doesNotContain("https://laptopgg.com/check", "/recommends/result", "/compare");
    }

    @Test
    void interpretRedirectsToPrefilledFormWithoutRawTextAndRecordsRules() throws Exception {
        String raw = "대학생이고 매일 통학해요. 예산은 120만원이에요.";
        MvcResult result = mvc.perform(post("/recommends/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", raw))
                .andExpect(status().isSeeOther())
                .andReturn();
        String location = result.getResponse().getHeader("Location");
        assertThat(location).startsWith("/recommends?")
                .contains("budget=1200000", "purpose=DOCUMENT", "carry=DAILY", "from=text", "ask=OS")
                .doesNotContain("통학", "%ED%86%B5%ED%95%99", "대학생");
        verify(insightRecorder).record(eq(InsightEvent.INTERPRET_RULES), eq(""), isNull(), any());
    }

    @Test
    void interpretLeavesAskedFieldsUnselectedExceptWindowsOs() throws Exception {
        MvcResult result = mvc.perform(post("/recommends/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", "롤을 좋아해요."))
                .andExpect(status().isSeeOther())
                .andReturn();
        String location = result.getResponse().getHeader("Location");
        assertThat(location).contains("purpose=LIGHT_GAME", "from=text",
                "ask=BUDGET", "ask=CARRY", "ask=OS");
        MvcResult formPage = mvc.perform(get(URI.create(location)))
                .andExpect(status().isOk())
                .andReturn();
        NeedsForm form = (NeedsForm) formPage.getModelAndView().getModel().get("needsForm");
        assertThat(form.getBudget()).isEmpty();
        assertThat(form.getPurpose()).isEqualTo("LIGHT_GAME");
        assertThat(form.getCarry()).isEmpty();
        assertThat(form.getOs()).containsExactly("WINDOWS_PREINSTALLED");
        assertThat(formPage.getModelAndView().getModel().get("asked"))
                .isEqualTo(List.of("CARRY", "BUDGET", "OS"));
    }

    @Test
    void interpretRejectsBlankTooLongAndCrossSiteWithHomeErrorPreserved() throws Exception {
        String blankText = "   ";
        MvcResult blank = mvc.perform(post("/recommends/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", blankText))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(blank.getModelAndView().getViewName()).isEqualTo("home");
        assertThat(blank.getModelAndView().getModel().get("interpretText")).isEqualTo(blankText);
        assertThat((String) blank.getModelAndView().getModel().get("interpretError")).isNotBlank();

        String tooLong = "가".repeat(501);
        MvcResult longResult = mvc.perform(post("/recommends/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", tooLong))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(longResult.getModelAndView().getViewName()).isEqualTo("home");
        assertThat(longResult.getModelAndView().getModel().get("interpretText")).isEqualTo(tooLong);
        assertThat((String) longResult.getModelAndView().getModel().get("interpretError")).contains("500자");

        mvc.perform(post("/recommends/interpret")
                        .header("Sec-Fetch-Site", "cross-site")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", "대학생이고 예산은 100만원이에요."))
                .andExpect(status().isForbidden());
        verifyNoInteractions(insightRecorder);
    }

    @Test
    void detailAndCompareRecordEventsButSkipBotUserAgents() throws Exception {
        mvc.perform(get("/laptops/" + aId)).andExpect(status().isOk());
        verify(insightRecorder).record(eq(InsightEvent.DETAIL_VIEW), eq("detail"), eq(aId), any());
        org.mockito.Mockito.clearInvocations(insightRecorder);

        mvc.perform(get("/laptops/" + aId).header("User-Agent", "Mozilla/5.0 (compatible; Googlebot/2.1)"))
                .andExpect(status().isOk());
        verifyNoInteractions(insightRecorder);

        mvc.perform(get("/compare").param("ids", String.valueOf(aId)).param("ids", String.valueOf(bId)))
                .andExpect(status().isOk());
        verify(insightRecorder).record(eq(InsightEvent.COMPARE_VIEW), eq("compare"), eq(aId), any());
        org.mockito.Mockito.clearInvocations(insightRecorder);

        mvc.perform(get("/compare").param("ids", String.valueOf(aId)).param("ids", String.valueOf(bId))
                        .header("User-Agent", "ExampleCrawler/1.0"))
                .andExpect(status().isOk());
        verifyNoInteractions(insightRecorder);
    }

    @Test
    void windowsSelfInstallAdjustmentShowsChangedMoreExpensiveProduct() throws Exception {
        insertLaptop("프리도스 게임 노트북", 1_300_000, "255H", "RTX5060", 16, 512, 14, 1.8,
                "freedos", "AVAILABLE", "FAM-D", true, null);
        MvcResult result = mvc.perform(get("/recommends/result")
                        .param("budget", "1500000")
                        .param("purpose", "LIGHT_GAME")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn();
        RecommendationResultPageModel page = (RecommendationResultPageModel) result.getModelAndView()
                .getModel().get("result");
        assertThat(page.a().name()).isEqualTo("B 노트북");
        ConditionAdjustmentView selfInstall = page.adjustments().stream()
                .filter(item -> item.key().equals("windows-self-install"))
                .findFirst().orElseThrow();
        assertThat(selfInstall.adjustedAName()).isEqualTo("프리도스 게임 노트북");
        assertThat(selfInstall.adjustedATotalCostWon()).isEqualTo(1_300_000L);
        assertThat(page.adjustments()).extracting(ConditionAdjustmentView::key)
                .doesNotContain("include-charger");
        String html = result.getResponse().getContentAsString();
        assertThat(html).contains("프리도스 게임 노트북", "class=\"adjust-amount\">1,300,000원", " · ")
                .doesNotContain("으로 바뀌어요", "충전기 무게가 확인된 제품이 없어 비교하지 못해요", "결과가 같아요");
    }

    @Test
    void noResultHidesAdjustmentsWithoutAChangedProductAndKeepsRelaxations() throws Exception {
        MvcResult result = mvc.perform(get("/recommends/result")
                        .param("budget", "100000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn();
        RecommendationResultPageModel page = (RecommendationResultPageModel) result.getModelAndView()
                .getModel().get("result");
        assertThat(page.a()).isNull();
        assertThat(page.adjustments()).isEmpty();
        assertThat(page.proposals()).hasSize(1);
        String html = result.getResponse().getContentAsString();
        assertThat(html).contains("추천 결과", "딱 맞는 제품은 없지만, 이건 어때요?", "예산 700,000원이면",
                        "예산을 넘어요", "노트북 도감 보기")
                .doesNotContain("조건을 바꿔 보면", "그래도 맞는 제품이 없어요");
    }

    @Test
    void conditionSummaryAndLineShowOnlySelfInstallWhenAllowed() throws Exception {
        MvcResult result = mvc.perform(get("/recommends/result")
                        .param("budget", "1500000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED", "WINDOWS_SELF_INSTALL"))
                .andExpect(status().isOk())
                .andReturn();
        RecommendationResultPageModel page = (RecommendationResultPageModel) result.getModelAndView()
                .getModel().get("result");
        assertThat(page.conditionLine()).contains("윈도우 직접 설치").doesNotContain("윈도우 포함", "윈도우 직접 설치 가능");
        assertThat(result.getResponse().getContentAsString())
                .contains("윈도우 직접 설치").doesNotContain("윈도우 포함", "윈도우 직접 설치 가능");
    }

    @Test
    void recommendationDetailLinksCarryAllConditionsAndDetailConnectsBackToResult() throws Exception {
        MvcResult result = mvc.perform(get("/recommends/result")
                        .param("budget", "950000")
                        .param("purpose", "DOCUMENT")
                        .param("also", "LIGHT_GAME")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED", "MACOS")
                        .param("priority", "PORTABILITY")
                        .param("license", "true")
                        .param("charger", "true")
                        .param("maxWeight", "1.5")
                        .param("minRam", "16")
                        .param("ramUpgrade", "true")
                        .param("minStorage", "256")
                        .param("minScreen", "14")
                        .param("maxScreen", "16")
                        .param("must", "weight", "ram"))
                .andExpect(status().isOk())
                .andReturn();
        RecommendationResultPageModel page = (RecommendationResultPageModel) result.getModelAndView()
                .getModel().get("result");
        assertThat(page.errors()).isEmpty();
        assertThat(page.a()).isNotNull();
        String detailUrl = page.a().detailUrl();
        assertThat(detailUrl).startsWith("/laptops/" + page.a().id() + "?");
        String expectedQuery = "budget=950000&purpose=DOCUMENT&also=LIGHT_GAME&carry=HOME"
                + "&os=WINDOWS_PREINSTALLED&os=MACOS&license=true&priority=PORTABILITY&charger=true"
                + "&maxWeight=1.5&minRam=16&ramUpgrade=true&minStorage=256&minScreen=14&maxScreen=16"
                + "&must=weight&must=ram";
        assertThat(detailUrl).isEqualTo("/laptops/" + page.a().id() + "?" + expectedQuery);

        MvcResult detailResult = mvc.perform(get(URI.create(detailUrl)))
                .andExpect(status().isOk())
                .andReturn();
        String detailHtml = detailResult.getResponse().getContentAsString().replace("&amp;", "&");
        assertThat(detailHtml)
                .contains("<link rel=\"canonical\" href=\"https://laptopgg.com/laptops/" + page.a().id() + "\">")
                .contains("추천 결과로 돌아가기")
                .contains("href=\"/recommends/result?" + expectedQuery + "\"")
                .contains("href=\"/recommends?" + expectedQuery + "\"")
                .contains("내 조건으로 추천받기");
        assertThat(detailHtml).doesNotContain("from=text", "ask=", "q=", "returnUrl");

        MvcResult returned = mvc.perform(get(URI.create("/recommends/result?" + expectedQuery)))
                .andExpect(status().isOk())
                .andReturn();
        RecommendationResultPageModel returnedPage = (RecommendationResultPageModel) returned
                .getModelAndView().getModel().get("result");
        assertThat(returnedPage.a().id()).isEqualTo(page.a().id());

        String directHtml = mvc.perform(get("/laptops/" + page.a().id()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(directHtml).doesNotContain("추천 결과로 돌아가기")
                .contains("href=\"/recommends\"", "내 조건으로 추천받기");
    }

    @Test
    void homeRendersNewEntryPointsAndHidesAiNoticeWhenDisabled() throws Exception {
        String html = mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String visibleBody = html.substring(html.indexOf("<body"));
        assertThat(html.indexOf("A 노트북")).isLessThan(html.indexOf("B 노트북"));
        assertThat(html).doesNotContain("보류 노트북");
        assertThat(html).contains(
                "<title>Laptop.GG · 나에게 맞는 노트북 추천</title>",
                "<meta name=\"description\" content=\"하는 일과 예산을 적으면 맞는 노트북과 감수할 점을 알려 드려요.\">");
        assertThat(visibleBody).contains(
                "어떤 노트북이 필요하세요?",
                "원하는 노트북",
                "placeholder=\"원하는 노트북을 적어 주세요\"",
                "maxlength=\"500\"",
                "노트북 추천 받기",
                "직접 고를게요",
                "이미 봐 둔 노트북이 있나요?",
                "action=\"/laptops\"",
                "찾기",
                "수수료는 추천 순서에 쓰지 않아요.",
                "가격 부담이 적은 노트북",
                "모두 보기",
                "이 사이트는 쿠팡 파트너스 활동의 일환으로, 이에 따른 일정액의 수수료를 제공받습니다.",
                "인스타그램 모음")
                .doesNotContain("이 노트북, 사도 될까요?",
                        "하는 일과 예산을 알려 주시면 사도 되는 제품과 감수할 점을 함께 알려 드려요.",
                        "하는 일과 예산을 적으면 맞는 노트북과 감수할 점을 알려 드려요.",
                        "이름이나 연락처는 적지 마세요. 적은 문장은 저장하지 않아요.",
                        "48시간 안에 가격을 확인한 제품만 추천해요.",
                        "확인하지 못한 사양은 모른다고 알려 드려요.",
                        "추천 기준",
                        "AI가 조건을 정리할 때 OpenAI로 전송될 수 있어요.",
                        "구매 전 확인",
                        "href=\"/check\"");
    }

    private long insertLaptop(String name, int price, String cpu, String gpu, int ram, int storage,
                              int screen, double weight, String os, String status, String family,
                              boolean fresh, String imageUrl) {
        OffsetDateTime checkedAt = fresh ? OffsetDateTime.now(ZoneOffset.UTC) : OffsetDateTime.parse("2020-01-01T00:00:00Z");
        String affiliateUrl = "https://link.coupang.com/a/" + name.substring(0, 1).toLowerCase();
        jdbc.update("""
                insert into laptop (name, image_url, price, cpu_manufacturer, cpu,
                    graphics_type, os, screen_size, resolution, brightness, refresh_rate, ram_size, ram_type,
                    is_ram_replaceable, tgp, thunderbolt_count, usbccount, usbacount, sd_card,
                    is_supports_pd_charging, battery_capacity, storage_capacity, storage_slot_count, weight,
                    price_checked_at, affiliate_url, affiliate_active, source_product_url, offer_status,
                    model_family, recommendation_reason, color_gamut)
                values (?, ?, ?, '인텔', ?, ?, ?, ?, '1920x1200', 300, 60, ?, 'LPDDR5X', true, 0, 1, 2, 1,
                    null, true, 55.0, ?, 1, ?, ?, ?, true,
                    'https://www.coupang.com/vp/products/123?itemId=4&vendorItemId=5', ?, ?, '내부 메모', 'sRGB 90%')
                """,
                name, imageUrl == null ? "/ui/laptop.svg" : imageUrl, price, cpu, gpu, os,
                screen, ram, storage, weight, checkedAt, affiliateUrl, status, family);
        return jdbc.queryForObject("select id from laptop where affiliate_url = ?", Long.class, affiliateUrl);
    }
}
