package going9.laptopgg.web;

import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.web.view.CheckPageModel;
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
        jdbc.update("delete from laptop_usage");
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
        assertThat(a.name()).isEqualTo("A 노트북");
        assertThat(a.id()).isEqualTo(aId);
        assertThat(a.totalCostWon()).isEqualTo(700_000L);
        assertThat(b.name()).isEqualTo("B 노트북");
        assertThat(b.id()).isEqualTo(bId);
        assertThat(b.totalCostWon()).isEqualTo(900_000L);
        assertThat(page.priceDifferenceWon()).isEqualTo(200_000L);
        assertThat(a.reasons()).isNotEmpty()
                .hasSizeLessThanOrEqualTo(2)
                .noneMatch(note -> note.code().equals("PRIMARY_FIT_OK")
                        || note.code().equals("SECONDARY_FIT_OK")
                        || note.code().equals("OS_INCLUDED"));
        assertThat(b.differences()).isNotEmpty();
        assertThat(page.conditionSummary()).anyMatch(line -> line.contains("예산"));
        assertThat(page.selectedPurposes()).containsExactly("DOCUMENT");
        assertThat(page.adjustments()).isEmpty();
        assertThat(page.conditionLine()).isEqualTo("문서·강의 · 거의 집에서 · 95만원 · 윈도우")
                .doesNotContain("최대", "포함");
        assertThat(page.differenceBand()).isNotNull();
        assertThat(page.differenceBand().extraCostLabel()).isEqualTo("B는 200,000원 더 내면");
        assertThat(page.differenceBand().advice()).contains("A", "B").doesNotContain("200,000원");
        assertThat(page.a().performanceLine()).contains("i5-1334U");
        assertThat(page.a().capacityLine()).contains("RAM 16GB", "SSD 256GB");
        assertThat(page.a().bodyLine()).contains("14형", "1.2kg", "윈도우 11 홈");
        String documentFit = page.a().fits().stream()
                .filter(fit -> fit.purpose().equals("DOCUMENT"))
                .map(fit -> fit.choiceLabel() + " " + fit.fitLabel())
                .findFirst().orElseThrow();
        String html = result.getResponse().getContentAsString();
        assertThat(html).contains("추천 결과", "조건 바꾸기", "문서·강의 · 거의 집에서 · 95만원 · 윈도우",
                        "가장 경제적인 선택", documentFit, "쿠팡에서 가격 보기", "자세히 보기",
                        "rel=\"nofollow sponsored noopener\"", "target=\"_blank\"",
                        "이 사이트는 쿠팡 파트너스 활동의 일환으로", "A 노트북", "B 노트북",
                        "B는 200,000원 더 내면", "좋아져요", "나빠져요")
                .doesNotContain("추천 A", "추천 B", "조건 조정", "조건을 바꿔 보면",
                        "좋아지는 점", "나빠지는 점",
                        "윈도우가 포함되어 있어 바로 사용할 수 있어요");
        verify(insightRecorder).record(eq(InsightEvent.RESULT_SHOWN), eq("A"), eq(aId), any());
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
        assertThat(html).contains("추천 결과", "가장 경제적인 선택")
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
        assertThat(page.relaxations()).extracting(RelaxationSuggestionView::kind)
                .containsExactly("RAISE_BUDGET", "ALLOW_SELF_INSTALL_AND_RAISE_BUDGET");
        RelaxationSuggestionView combined = page.relaxations().get(1);
        assertThat(combined.label())
                .isEqualTo("윈도우를 직접 설치하면 1,100,000원부터 있어요. 윈도우 구입비는 별도예요.");
        assertThat(combined.shortLabel()).isEqualTo("직접 설치하고 예산 올리기");
        assertThat(combined.amountText()).isEqualTo("1,100,000원 + 윈도우 구입비");
        assertThat(combined.exampleLaptopId()).isEqualTo(freedosId);
        assertThat(combined.exampleTotalCostWon()).isEqualTo(1_100_000L);
        assertThat(combined.resultUrl())
                .contains("budget=1100000", "os=WINDOWS_PREINSTALLED", "os=WINDOWS_SELF_INSTALL");
        String noResultHtml = result.getResponse().getContentAsString();
        assertThat(noResultHtml)
                .contains("이렇게 바꾸면 있어요", "직접 설치하고 예산 올리기", "1,100,000원 + 윈도우 구입비")
                .doesNotContain("그래도 맞는 제품이 없어요",
                        "윈도우를 직접 설치하면 1,100,000원부터 있어요. 윈도우 구입비는 별도예요.");

        MvcResult followed = mvc.perform(get(java.net.URI.create(combined.resultUrl())))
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
        assertThat(page.relaxations()).isNotEmpty();
        RelaxationSuggestionView raise = page.relaxations().stream()
                .filter(item -> item.kind().equals("RAISE_BUDGET"))
                .findFirst().orElseThrow();
        assertThat(raise.resultUrl()).contains("/recommends/result?").contains("budget=700000");
        assertThat(raise.label()).contains("예산");
        assertThat(page.noResultReasons()).hasSizeLessThanOrEqualTo(3);
        assertThat(page.noResultReasons()).extracting(reason -> reason.count())
                .isSortedAccordingTo(java.util.Comparator.reverseOrder());
        String html = result.getResponse().getContentAsString();
        assertThat(html).contains("조건에 맞는 제품을 찾지 못했어요", "노트북 도감 보기", "예산을 넘어요")
                .doesNotContain("추천할 상품이 없어요");
        verify(insightRecorder).record(eq(InsightEvent.RESULT_EMPTY), eq(""), isNull(), any());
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
        assertThat(page.conditionSummary()).anyMatch(line -> line.contains("문서 작업"));
    }

    @Test
    void invalidConditionsShowReasonsOnScreen() throws Exception {
        String html = mvc.perform(get("/recommends/result").param("budget", "0").param("purpose", "NOPE"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("role=\"alert\"", "예산은 0원보다 커야 해요");
    }

    @Test
    void postRecommendApiKeepsLegacyJsonKeysAndUsesEngineOrder() throws Exception {
        String json = mvc.perform(post("/api/recommends")
                        .contentType("application/json")
                        .content("{\"budget\":950000,\"maxWeightKg\":2.0,\"useCase\":\"OFFICE_STUDY\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(aId))
                .andExpect(jsonPath("$.content[0].name").value("A 노트북"))
                .andExpect(jsonPath("$.content[0].score").value(100.0))
                .andExpect(jsonPath("$.content[0].manufacturer").value("A"))
                .andExpect(jsonPath("$.content[0].reasons").isArray())
                .andExpect(jsonPath("$.content[1].id").value(bId))
                .andExpect(jsonPath("$.content[1].score").value(100.0))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(false))
                .andExpect(jsonPath("$.sort").isArray())
                .andReturn().getResponse().getContentAsString();
        assertThat(json).contains("\"id\"", "\"score\"", "\"imgLink\"", "\"price\"", "\"name\"",
                "\"manufacturer\"", "\"weight\"", "\"screenSize\"", "\"cpu\"", "\"gpu\"",
                "\"resolutionLabel\"", "\"reasons\"", "\"affiliatePriceDate\"");
        assertThat(json).doesNotContain("affiliateUrl", "recommendationReason");
    }

    @Test
    void getRecommendationsApiReturnsOwnRecordsAndOnlyEligibleAffiliateUrls() throws Exception {
        String json = mvc.perform(get("/api/recommendations")
                        .param("budget", "950000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendations[0].id").value(aId))
                .andExpect(jsonPath("$.recommendations[0].affiliateUrl")
                        .value("https://link.coupang.com/a/a"))
                .andExpect(jsonPath("$.recommendations[1].id").value(bId))
                .andExpect(jsonPath("$.recommendations[0].reasons[0].code").exists())
                .andExpect(jsonPath("$.primaryPurpose").value("DOCUMENT"))
                .andReturn().getResponse().getContentAsString();
        assertThat(json).doesNotContain("recommendationReason", "evaluated", "economical");
    }

    @Test
    void publicGetQueriesAndCheckFieldsDropControlCharactersAndBoundLengths() throws Exception {
        MvcResult directory = mvc.perform(get("/laptops")
                        .param("q", "A\u0000" + "x".repeat(150)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(directory.getModelAndView().getModel().get("q"))
                .isEqualTo("A" + "x".repeat(99));

        MvcResult check = mvc.perform(get("/check")
                        .param("q", "A\u0000B")
                        .param("name", "점검\u0000" + "가".repeat(300))
                        .param("cpu", "356H\u0007")
                        .param("gpu", "RTX\u00005070" + "x".repeat(300))
                        .param("targetOs", "Windows\u001f 11 Home"))
                .andExpect(status().isOk())
                .andReturn();
        CheckPageModel page = (CheckPageModel) check.getModelAndView().getModel().get("checkPage");
        assertThat(page.form().getQ()).isEqualTo("AB");
        assertThat(page.form().getName()).isEqualTo("점검" + "가".repeat(253)).hasSize(255);
        assertThat(page.form().getCpu()).isEqualTo("356H");
        assertThat(page.form().getGpu()).startsWith("RTX5070").hasSize(255);
        assertThat(page.form().getTargetOs()).isEqualTo("Windows 11 Home");
        assertThat(page.form().getQ().chars().anyMatch(Character::isISOControl)).isFalse();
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
        String legacyApi = mvc.perform(post("/api/recommends")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"budget\":950000,\"maxWeightKg\":2.0,\"useCase\":\"OFFICE_STUDY\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(legacyApi).contains("\"cpu\":\"340\"").doesNotContain("AMD 340");
    }

    @Test
    void freedosCatalogCardAndMixedCompareMarkSalePriceBasisWithoutTotalCostClaim() throws Exception {
        jdbc.update("update laptop set os = 'freedos' where id = ?", aId);
        String catalogHtml = mvc.perform(get("/laptops").param("q", "노트북"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(catalogHtml).contains("윈도우 구입비 별도");
        assertThat(catalogHtml.split("윈도우 구입비 별도", -1).length - 1).isEqualTo(1);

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
                .containsExactly("윈도우 구입비 별도", null);
        assertThat(priceRow.cells()).allMatch(cell -> cell.standing() == ComparePageModel.Standing.NONE);
        String html = compare.getResponse().getContentAsString();
        assertThat(html)
                .doesNotContain("판매가 기준", "판매가가 20만원", "가격이 20만원", "총비용", "compare-summary")
                .contains("compare-table");
        assertThat(html.split("윈도우 구입비 별도", -1).length - 1).isEqualTo(2);
    }

    @Test
    void nonFreedosOsHasNoWindowsCostNoteOnCatalogCompareOrDetail() throws Exception {
        for (String os : List.of("Linux", "Windows 11 Home", "macOS Tahoe", "알 수 없음", "Windows 미포함")) {
            jdbc.update("update laptop set os = ? where id = ?", os, aId);
            String catalogHtml = mvc.perform(get("/laptops").param("q", "노트북"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(catalogHtml).as(os).doesNotContain("윈도우 구입비 별도");

            String compareHtml = mvc.perform(get("/compare")
                            .param("ids", String.valueOf(aId))
                            .param("ids", String.valueOf(bId)))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(compareHtml).as(os).doesNotContain("윈도우 구입비 별도");

            String detailHtml = mvc.perform(get("/laptops/" + aId))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(detailHtml).as(os).doesNotContain("윈도우 구입비 별도");
        }
    }

    @Test
    void checkPageEscapesHtmlInManualProductNameAndKeepsParenthesesGrouped() throws Exception {
        String html = mvc.perform(get("/check")
                        .param("name", "<img src=x onerror=alert(1)> (<b>16GB</b>)")
                        .param("price", "700000")
                        .param("cpu", "N100")
                        .param("gpu", "Intel Graphics")
                        .param("ram", "8")
                        .param("storage", "256")
                        .param("screen", "14")
                        .param("weight", "1.2")
                        .param("targetOs", "Windows 11 Home")
                        .param("ramUpgradeable", "false")
                        .param("budget", "150")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html)
                .contains("&lt;img src=x onerror=alert<span class=\"name-group\">(1)</span>&gt; "
                        + "<span class=\"name-group\">(&lt;b&gt;16GB&lt;/b&gt;)</span>")
                .doesNotContain("<img src=x onerror=alert(1)>")
                .doesNotContain("<b>16GB</b>");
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
        assertThat(html).contains("프리도스 추천 노트북", "판매가", "윈도우 구입비 별도", "총비용")
                .doesNotContain("확인 못 함");
        RecommendationResultPageModel page = (RecommendationResultPageModel) mvc.perform(get("/recommends/result")
                        .param("budget", "900000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_SELF_INSTALL"))
                .andReturn().getModelAndView().getModel().get("result");
        assertThat(page.a().id()).isEqualTo(freedosId);
        assertThat(page.a().windowsCostUnknown()).isTrue();
        assertThat(page.a().unknowns()).noneMatch(unknown -> unknown.code().equals("WINDOWS_COST_UNKNOWN"));
        assertThat(page.a().unknownSummary()).doesNotContain("윈도우 구입비");
    }

    @Test
    void manualPurchaseCheckNeverExportsAffiliateUrl() throws Exception {
        String html = mvc.perform(get("/check")
                        .param("name", "직접 입력 노트북")
                        .param("price", "700000")
                        .param("cpu", "N100")
                        .param("gpu", "Intel Graphics")
                        .param("ram", "8")
                        .param("storage", "256")
                        .param("screen", "14")
                        .param("weight", "1.2")
                        .param("os", "Windows 11 Home")
                        .param("ramUpgradeable", "false")
                        .param("budget", "950000")
                        .param("purpose", "DOCUMENT"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("조건부로 괜찮아요", "직접 입력 노트북");
        assertThat(html).doesNotContain("쿠팡에서 보기");
    }

    @Test
    void directoryCompareCheckAndSitemapUseNewEngineWithoutLeakingInternalMemo() throws Exception {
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

        String searched = mvc.perform(get("/check").param("q", "A"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(searched).contains("검색 결과", "A 노트북");
        mvc.perform(get("/check").param("id", String.valueOf(heldId)).param("budget", "950000")
                        .param("purpose", "DOCUMENT").param("targetOs", "").param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk());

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
        assertThat(sitemap).contains("https://laptopgg.com/check", "https://laptopgg.com/laptops")
                .doesNotContain("/recommends/result", "/compare");
    }

    @Test
    void registeredPurchaseCheckKeepsEligibilityAndShowsSellerQuestions() throws Exception {
        String html = mvc.perform(get("/check").param("id", String.valueOf(aId))
                        .param("budget", "950000")
                        .param("purpose", "DOCUMENT"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("A 노트북");
        assertThat(html).doesNotContain("recommendationReason");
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
    void detailCompareAndCheckRecordEventsButSkipBotUserAgents() throws Exception {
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

        mvc.perform(get("/check").param("id", String.valueOf(aId))
                        .param("budget", "950000").param("purpose", "DOCUMENT"))
                .andExpect(status().isOk());
        verify(insightRecorder).record(eq(InsightEvent.CHECK_DONE), eq("check"), eq(aId), any());
        org.mockito.Mockito.clearInvocations(insightRecorder);

        mvc.perform(get("/check").param("id", String.valueOf(aId))
                        .param("budget", "950000").param("purpose", "DOCUMENT")
                        .header("User-Agent", "Mozilla/5.0 Spider"))
                .andExpect(status().isOk());
        verifyNoInteractions(insightRecorder);
    }

    @Test
    void checkTargetOsDoesNotClearConditionOsWhenEmpty() throws Exception {
        String html = mvc.perform(get("/check")
                        .param("name", "직접 입력 노트북")
                        .param("price", "700000")
                        .param("cpu", "i5-1334U")
                        .param("gpu", "Intel Graphics")
                        .param("ram", "16")
                        .param("storage", "512")
                        .param("screen", "14")
                        .param("weight", "1.2")
                        .param("targetOs", "")
                        .param("os", "WINDOWS_PREINSTALLED")
                        .param("budget", "950000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "SOMETIMES"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).doesNotContain("운영체제 조건을 선택해 주세요", "운영체제 조건을 확인해 주세요");
        assertThat(html).contains("직접 입력 노트북", "check-result");
    }

    @Test
    void checkInterpretRedirectsWithOnlyInterpretedFieldsAndRejectsBadInput() throws Exception {
        String raw = "한정특가 재고있음 삼성 NT950XFG-KC52 i5-1334U 16GB 512GB 14인치 1.2kg 윈도우 11 80만원";
        MvcResult result = mvc.perform(post("/check/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", raw))
                .andExpect(status().isSeeOther())
                .andReturn();
        String location = result.getResponse().getHeader("Location");
        assertThat(location).startsWith("/check?")
                .contains("price=800000", "cpu=i5-1334U", "ram=16", "storage=512",
                        "screen=14", "weight=1.2", "interpreted=1")
                .doesNotContain("text=", "한정특가", "재고있음",
                        java.net.URLEncoder.encode("한정특가", java.nio.charset.StandardCharsets.UTF_8));

        mvc.perform(post("/check/interpret")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", "가".repeat(501)))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/check/interpret")
                        .header("Sec-Fetch-Site", "cross-site")
                        .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                        .param("text", "삼성 노트북"))
                .andExpect(status().isForbidden());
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
        assertThat(page.a().name()).isEqualTo("A 노트북");
        ConditionAdjustmentView selfInstall = page.adjustments().stream()
                .filter(item -> item.key().equals("windows-self-install"))
                .findFirst().orElseThrow();
        assertThat(selfInstall.changed()).isTrue();
        assertThat(selfInstall.adjustedAName()).isEqualTo("프리도스 게임 노트북");
        assertThat(selfInstall.adjustedATotalCostWon()).isEqualTo(1_300_000L);
        assertThat(selfInstall.resultText()).contains("프리도스 게임 노트북", "1,300,000원")
                .doesNotContain("결과가 같아요");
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
        String html = result.getResponse().getContentAsString();
        assertThat(html).contains("추천 결과", "조건에 맞는 제품을 찾지 못했어요", "예산을 넘어요", "노트북 도감 보기")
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
        assertThat(page.conditionSummary()).contains("운영체제 윈도우 직접 설치 가능");
        assertThat(page.conditionSummary()).noneMatch(line -> line.contains("윈도우 포함"));
        assertThat(page.conditionLine()).contains("윈도우 직접 설치").doesNotContain("윈도우 포함", "윈도우 직접 설치 가능");
        assertThat(result.getResponse().getContentAsString())
                .contains("윈도우 직접 설치").doesNotContain("윈도우 포함", "윈도우 직접 설치 가능");
    }

    @Test
    void checkPageShowsResultFirstFoldsInputsAndFiltersIrrelevantUnknowns() throws Exception {
        String html = mvc.perform(get("/check")
                        .param("name", "직접 입력 점검")
                        .param("price", "900000")
                        .param("cpu", "i5-1334U")
                        .param("ram", "16")
                        .param("storage", "512")
                        .param("screen", "14")
                        .param("weight", "1.2")
                        .param("targetOs", "Windows 11 Home")
                        .param("budget", "1500000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html.indexOf("class=\"check-result\"")).isLessThan(html.indexOf("class=\"check-recheck\""));
        assertThat(html).contains("다른 상품이나 조건으로 다시 확인하기");
        assertThat(html).contains("확인하지 못한 점", "RAM 증설 가능 여부가 확인되지 않았어요.",
                "화면 밝기가 확인되지 않았어요.", "배터리 용량이 확인되지 않았어요.")
                .doesNotContain("GPU 모델명을 알려 주세요", "색역 커버리지는 몇 %인가요");
        assertThat(count(html, "data-copy-block-button")).isEqualTo(1);
        assertThat(html).contains("질문 모두 복사");
        assertThat(count(html, "data-copy-sentence")).isEqualTo(3);
    }

    @Test
    void checkBuyButtonChangesForNonBuyVerdict() throws Exception {
        String buy = mvc.perform(get("/check")
                        .param("id", String.valueOf(aId))
                        .param("budget", "950000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(buy).contains("사도 괜찮아요", "class=\"button button-primary\"")
                .contains(">쿠팡에서 보기</a>");

        String conditional = mvc.perform(get("/check")
                        .param("id", String.valueOf(aId))
                        .param("budget", "950000")
                        .param("purpose", "LIGHT_GAME")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(conditional).contains("조건부로 괜찮아요", "class=\"button button-secondary\"")
                .contains(">그래도 쿠팡에서 보기</a>");
    }

    @Test
    void recommendationDetailLinksCarryAllConditionsAndDetailConnectsBackToResultAndCheck() throws Exception {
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
                .contains("href=\"/check?id=" + page.a().id() + "&" + expectedQuery + "\"");
        assertThat(detailHtml).doesNotContain("from=text", "ask=", "q=", "returnUrl");

        MvcResult checkResult = mvc.perform(get(URI.create(
                        "/check?id=" + page.a().id() + "&" + expectedQuery)))
                .andExpect(status().isOk())
                .andReturn();
        CheckPageModel checkPage = (CheckPageModel) checkResult.getModelAndView().getModel().get("checkPage");
        assertThat(checkPage.errors()).isEmpty();
        assertThat(checkPage.result()).isNotNull();
        assertThat(checkPage.form().getAlso()).containsExactly("LIGHT_GAME");
        assertThat(checkPage.form().getCarry()).isEqualTo("HOME");
        assertThat(checkPage.form().getPriority()).isEqualTo("PORTABILITY");
        assertThat(checkPage.form().getLicense()).isEqualTo("true");
        assertThat(checkPage.form().getCharger()).isEqualTo("true");
        assertThat(checkPage.result().conditionLine())
                .isEqualTo("문서·강의, 롤·발로란트 · 거의 집에서 · 95만원 · 윈도우, 맥");
        assertThat(checkResult.getResponse().getContentAsString())
                .contains("name=\"also\"", "data-also-label=\"LIGHT_GAME\"",
                        "name=\"priority\"", "value=\"PORTABILITY\"",
                        "name=\"maxWeight\"", "value=\"1.5\"",
                        "name=\"must\"", "value=\"weight\"");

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
                .contains("href=\"/check?id=" + page.a().id() + "\"");
    }

    @Test
    void checkFormSupportsAlsoAndSearchCandidateLinksKeepEditedConditionsWithoutDuplicates() throws Exception {
        MvcResult initial = mvc.perform(get("/check")
                        .param("id", String.valueOf(aId))
                        .param("budget", "120")
                        .param("purpose", "DOCUMENT")
                        .param("also", "LIGHT_GAME")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED")
                        .param("priority", "PERFORMANCE")
                        .param("charger", "true"))
                .andExpect(status().isOk())
                .andReturn();
        CheckPageModel initialPage = (CheckPageModel) initial.getModelAndView().getModel().get("checkPage");
        assertThat(initialPage.form().getAlso()).containsExactly("LIGHT_GAME");
        assertThat(initialPage.result()).isNotNull();
        assertThat(initialPage.result().conditionLine())
                .isEqualTo("문서·강의, 롤·발로란트 · 매일 휴대 · 120만원 · 윈도우");
        String initialHtml = initial.getResponse().getContentAsString();
        assertThat(initialHtml).contains("함께 하는 일", "name=\"also\"", "data-also-label=\"LIGHT_GAME\"");

        MvcResult searched = mvc.perform(get("/check")
                        .param("q", "B")
                        .param("budget", "120")
                        .param("purpose", "DOCUMENT")
                        .param("also", "LIGHT_GAME")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED")
                        .param("priority", "PERFORMANCE")
                        .param("charger", "true"))
                .andExpect(status().isOk())
                .andReturn();
        @SuppressWarnings("unchecked")
        Map<Long, String> urls = (Map<Long, String>) searched.getModelAndView().getModel().get("candidateUrls");
        assertThat(urls.get(bId)).isEqualTo("/check?id=" + bId
                + "&budget=120&purpose=DOCUMENT&also=LIGHT_GAME&carry=DAILY&os=WINDOWS_PREINSTALLED"
                + "&priority=PERFORMANCE&charger=true&q=B&step=conditions");

        String clearedHtml = searched.getResponse().getContentAsString();
        assertThat(clearedHtml).contains("data-check-search", "data-check-form");

        MvcResult cleared = mvc.perform(get("/check")
                        .param("q", "B")
                        .param("budget", "120")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn();
        @SuppressWarnings("unchecked")
        Map<Long, String> clearedUrls = (Map<Long, String>) cleared.getModelAndView().getModel().get("candidateUrls");
        assertThat(clearedUrls.get(bId))
                .doesNotContain("also=")
                .contains("budget=120", "carry=DAILY", "q=B");

        MvcResult deduped = mvc.perform(get("/check")
                        .param("q", "B")
                        .param("budget", "120")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED", "WINDOWS_PREINSTALLED", "MACOS"))
                .andExpect(status().isOk())
                .andReturn();
        @SuppressWarnings("unchecked")
        Map<Long, String> dedupedUrls = (Map<Long, String>) deduped.getModelAndView().getModel().get("candidateUrls");
        String dedupedUrl = dedupedUrls.get(bId);
        assertThat(count(dedupedUrl, "os=WINDOWS_PREINSTALLED")).isEqualTo(1);
        assertThat(count(dedupedUrl, "os=MACOS")).isEqualTo(1);

        MvcResult blankBudget = mvc.perform(get("/check")
                        .param("q", "B")
                        .param("budget", "")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn();
        @SuppressWarnings("unchecked")
        Map<Long, String> blankUrls = (Map<Long, String>) blankBudget.getModelAndView().getModel().get("candidateUrls");
        assertThat(blankUrls.get(bId)).contains("budget=", "q=B")
                .doesNotContain("budget=150");

        MvcResult blankOs = mvc.perform(get("/check")
                        .param("q", "B")
                        .param("budget", "120")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "DAILY")
                        .param("os", ""))
                .andExpect(status().isOk())
                .andReturn();
        @SuppressWarnings("unchecked")
        Map<Long, String> blankOsUrls = (Map<Long, String>) blankOs.getModelAndView().getModel().get("candidateUrls");
        assertThat(blankOsUrls.get(bId)).contains("os=", "q=B")
                .doesNotContain("os=WINDOWS_PREINSTALLED");

        MvcResult blankOsTarget = mvc.perform(get("/check")
                        .param("id", String.valueOf(aId))
                        .param("budget", "120")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "DAILY")
                        .param("os", ""))
                .andExpect(status().isOk())
                .andReturn();
        CheckPageModel blankOsPage = (CheckPageModel) blankOsTarget.getModelAndView().getModel().get("checkPage");
        assertThat(blankOsPage.result()).isNull();
        assertThat(blankOsPage.errors()).contains("사용할 운영체제를 하나 이상 선택해 주세요.");
    }

    @Test
    void checkAlsoValidationFollowsExistingRulesAndVideoEditChangesVerdict() throws Exception {
        jdbc.update("delete from laptop");
        long hpId = insertLaptop("HP 14-EP0312STU", 877_280, "i5-1334U", "Intel Graphics", 16, 256, 14, 1.4,
                "Windows 11 Home", "AVAILABLE", "FAM-HP", true, null);
        String buffer = mvc.perform(get("/check")
                        .param("id", String.valueOf(hpId))
                        .param("budget", "120")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(buffer).contains("사도 괜찮아요", "class=\"button button-primary\"");

        MvcResult withVideo = mvc.perform(get("/check")
                        .param("id", String.valueOf(hpId))
                        .param("budget", "120")
                        .param("purpose", "DOCUMENT")
                        .param("also", "VIDEO_EDIT")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn();
        CheckPageModel page = (CheckPageModel) withVideo.getModelAndView().getModel().get("checkPage");
        assertThat(page.result()).isNotNull();
        assertThat(page.result().verdict()).isEqualTo("OTHER_OPTION");
        assertThat(page.result().warnings()).anyMatch(note -> note.text().contains("부가 용도인 영상 편집에는 성능이 부족해요."));
        assertThat(withVideo.getResponse().getContentAsString())
                .contains("다른 옵션이 나아요", "부가 용도인 영상 편집에는 성능이 부족해요.", "영상 편집");

        String duplicatePrimary = mvc.perform(get("/check")
                        .param("id", String.valueOf(hpId))
                        .param("budget", "120")
                        .param("purpose", "DOCUMENT", "LIGHT_GAME")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(duplicatePrimary).contains("주 용도를 확인해 주세요");

        String tooManyAlso = mvc.perform(get("/check")
                        .param("id", String.valueOf(hpId))
                        .param("budget", "120")
                        .param("purpose", "DOCUMENT")
                        .param("also", "CODING", "PHOTO_DESIGN", "VIDEO_EDIT", "LIGHT_GAME")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(tooManyAlso).contains("함께 하는 일은 3개까지 고를 수 있어요.");

        String invalidAlso = mvc.perform(get("/check")
                        .param("id", String.valueOf(hpId))
                        .param("budget", "120")
                        .param("purpose", "DOCUMENT")
                        .param("also", "NOPE")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(invalidAlso).contains("부가 용도를 확인해 주세요: NOPE");
    }

    private static int count(String text, String needle) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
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
                "확인하기",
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
                        "AI가 조건을 정리할 때 OpenAI로 전송될 수 있어요.");
    }

    private long insertLaptop(String name, int price, String cpu, String gpu, int ram, int storage,
                              int screen, double weight, String os, String status, String family,
                              boolean fresh, String imageUrl) {
        OffsetDateTime checkedAt = fresh ? OffsetDateTime.now(ZoneOffset.UTC) : OffsetDateTime.parse("2020-01-01T00:00:00Z");
        String affiliateUrl = "https://link.coupang.com/a/" + name.substring(0, 1).toLowerCase();
        jdbc.update("""
                insert into laptop (name, image_url, detail_page, price, cpu_manufacturer, cpu,
                    graphics_type, os, screen_size, resolution, brightness, refresh_rate, ram_size, ram_type,
                    is_ram_replaceable, tgp, thunderbolt_count, usbccount, usbacount, sd_card,
                    is_supports_pd_charging, battery_capacity, storage_capacity, storage_slot_count, weight,
                    price_checked_at, affiliate_url, affiliate_active, source_product_url, offer_status,
                    model_family, recommendation_reason, color_gamut)
                values (?, ?, ?, ?, '인텔', ?, ?, ?, ?, '1920x1200', 300, 60, ?, 'LPDDR5X', true, 0, 1, 2, 1,
                    null, true, 55.0, ?, 1, ?, ?, ?, true,
                    'https://www.coupang.com/vp/products/123?itemId=4&vendorItemId=5', ?, ?, '내부 메모', 'sRGB 90%')
                """,
                name, imageUrl == null ? "/ui/laptop.svg" : imageUrl, "/laptops/x", price, cpu, gpu, os,
                screen, ram, storage, weight, checkedAt, affiliateUrl, status, family);
        return jdbc.queryForObject("select id from laptop where affiliate_url = ?", Long.class, affiliateUrl);
    }
}
