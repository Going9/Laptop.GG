package going9.laptopgg.web;

import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.web.view.ConditionChipView;
import going9.laptopgg.web.view.RecommendationResultPageModel;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
    void homeListsCategoriesWithStartPriceAndCategoryClickLeadsToBudgetCard() throws Exception {
        String home = mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(home).contains("쓰는 일로 바로 고르기", "대학생 과제", "이동 많은 직장인", "직접 고를게요",
                        "placeholder=\"예) 개발자예요. 램 32GB에 1.5kg 이하, 예산은 180만원이에요\"",
                        "href=\"/recommends/ask?category=STUDENT\"", "만원부터")
                .doesNotContain("data-example-text", "100만원 대학생", "170만원 코딩");

        String budget = mvc.perform(get("/recommends/ask").param("category", "STUDENT"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(budget).contains("예산은 얼마까지 괜찮으세요?", "card-budget", "확인")
                .doesNotContain("주로 무엇을 하세요?");

        MvcResult redirect = mvc.perform(get("/recommends/ask")
                        .param("category", "STUDENT")
                        .param("budget", "950000"))
                .andExpect(status().isSeeOther())
                .andReturn();
        String location = redirect.getResponse().getHeader("Location");
        assertThat(location).startsWith("/recommends/result?")
                .contains("category=STUDENT", "budget=950000");
        mvc.perform(get(URI.create(location)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("추천 결과")))
                .andExpect(content().string(containsString("대학생 과제")));
    }

    @Test
    void categoryAndBudgetQuestionCardWorksWithoutCategoryChoice() throws Exception {
        String category = mvc.perform(get("/recommends/ask"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(category).contains("주로 무엇을 하세요?", "대학생 과제", "맥북", "name=\"category\"");
    }

    @Test
    void resultPageShowsTopConditionsBaseFoldEditAndRemoveTargets() throws Exception {
        MvcResult result = mvc.perform(get("/recommends/result")
                        .param("category", "COMMUTER")
                        .param("budget", "1500000")
                        .param("set", "weight:MUST:1.3")
                        .param("set", "asTier:MUST:2"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"))
                .andReturn();
        String html = result.getResponse().getContentAsString();
        assertThat(html).contains("추천 결과", "조건 바꾸기", "이동 많은 직장인", "150만원 이하",
                        "1.3kg 이하 <b>꼭</b>", "AS 편한 제조사 <b>꼭</b>", "기본 조건",
                        "aria-label=\"1.3kg 이하 꼭 빼기\"", "set=asTier:MUST:2",
                        "href=\"/recommends?category=COMMUTER")
                .doesNotContain("set=weight:OFF", "티어", "등급", "나쁜", "최악");
        RecommendationResultPageModel page = (RecommendationResultPageModel) result.getModelAndView()
                .getModel().get("result");
        assertThat(page.errors()).isEmpty();
        assertThat(page.topConditions()).extracting(chip -> chip.label())
                .contains("이동 많은 직장인", "150만원 이하", "1.3kg 이하 꼭", "AS 편한 제조사 꼭");
        assertThat(page.baseConditionCount()).isGreaterThan(0);
        assertThat(page.needs().category()).isEqualTo("COMMUTER");
        ConditionChipView weightChip = page.topConditions().stream()
                .filter(chip -> chip.label().equals("1.3kg 이하 꼭")).findFirst().orElseThrow();
        assertThat(weightChip.removeUrl())
                .doesNotContain("weight", "OFF")
                .contains("set=asTier:MUST:2");
    }

    @Test
    void userConditionSameAsCategoryStaysInUrlAndShowsAsTopCondition() throws Exception {
        MvcResult redirect = mvc.perform(get("/recommends/result")
                        .param("purpose", "CODING")
                        .param("minRam", "32")
                        .param("budget", "2000000"))
                .andExpect(status().isSeeOther())
                .andReturn();
        String location = redirect.getResponse().getHeader("Location");
        assertThat(location).contains("category=DEVELOPER", "budget=2000000", "set=ram:WANT:32");
        MvcResult result = mvc.perform(get(URI.create(location)))
                .andExpect(status().isOk())
                .andReturn();
        RecommendationResultPageModel page = (RecommendationResultPageModel) result.getModelAndView()
                .getModel().get("result");
        assertThat(page.errors()).isEmpty();
        assertThat(page.topConditions()).extracting(chip -> chip.label())
                .contains("RAM 32GB 이상 되도록");
        assertThat(page.baseConditions()).extracting(chip -> chip.label())
                .contains("RAM 16GB 이상 꼭")
                .allMatch(label -> label.startsWith("CPU ") || !label.startsWith("문서용"));
    }

    @Test
    void conditionPickerShowsCatalogGroupsAndSubmittedFormPreservesOnlyUserChanges() throws Exception {
        String html = mvc.perform(get("/recommends")
                        .param("category", "COMMUTER")
                        .param("budget", "1500000")
                        .param("set", "weight:MUST:1.3"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("조건 고르기", "쓰는 일", "예산", "들고 다니기", "운영체제",
                        "휴대", "성능", "화면", "제조사", "name=\"category\"", "value=\"COMMUTER\"",
                        "name=\"must_weight\"", "value=\"1.3\"", "selected=\"selected\"",
                        "name=\"must_brandInclude\"", "value=\"SAMSUNG\"",
                        "data-category-templates=")
                .doesNotContain("name=\"purpose\"", "name=\"maxWeight\"", "name=\"minRam\"",
                        "style=\"")
                .contains("name=\"existingSet\"", "value=\"weight:MUST:1.3\"");
        MvcResult formRedirect = mvc.perform(get("/recommends/result")
                        .param("baseCategory", "COMMUTER")
                        .param("category", "STUDENT")
                        .param("budget", "150")
                        .param("must_carry", "DAILY")
                        .param("must_os", "WINDOWS_PREINSTALLED")
                        .param("must_cpuTier", "2")
                        .param("must_ram", "16")
                        .param("must_weight", "1.3")
                        .param("want_battery", "65")
                        .param("want_usbC", "true")
                        .param("want_asTier", "2"))
                .andExpect(status().isSeeOther())
                .andReturn();
        String canonical = formRedirect.getResponse().getHeader("Location");
        assertThat(canonical).contains("category=STUDENT", "budget=1500000", "set=weight:MUST:1.3")
                .doesNotContain("baseCategory", "must_weight", "battery");
        MvcResult result = mvc.perform(get(URI.create(canonical)))
                .andExpect(status().isOk())
                .andReturn();
        RecommendationResultPageModel page = (RecommendationResultPageModel) result.getModelAndView()
                .getModel().get("result");
        assertThat(page.errors()).isEmpty();
        assertThat(page.needs().category()).isEqualTo("STUDENT");
        assertThat(page.topConditions()).extracting(chip -> chip.label())
                .contains("대학생 과제", "1.3kg 이하 꼭");
        assertThat(page.baseConditions()).extracting(chip -> chip.label())
                .contains("배터리 55Wh 이상 되도록");
    }

    @Test
    void legacyGetAndApiTranslateOldParametersWhileOnlyPagesRedirect() throws Exception {
        MvcResult redirect = mvc.perform(get("/recommends/result")
                        .param("budget", "950000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED")
                        .param("maxWeight", "1.4")
                        .param("must", "weight")
                        .param("minRam", "16"))
                .andExpect(status().isSeeOther())
                .andReturn();
        String location = redirect.getResponse().getHeader("Location");
        assertThat(location).startsWith("/recommends/result?")
                .contains("category=STUDENT", "budget=950000", "set=weight:MUST:1.4",
                        "set=ram:WANT:16")
                .doesNotContain("purpose=", "carry=", "maxWeight=", "minRam=");

        String macRedirect = mvc.perform(get("/recommends/result")
                        .param("budget", "1500000")
                        .param("purpose", "DOCUMENT")
                        .param("os", "MACOS"))
                .andExpect(status().isSeeOther())
                .andReturn().getResponse().getHeader("Location");
        assertThat(macRedirect).startsWith("/recommends/result?")
                .contains("category=MACBOOK", "budget=1500000");

        String api = mvc.perform(get("/api/recommendations")
                        .param("budget", "950000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "HOME")
                        .param("os", "WINDOWS_PREINSTALLED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.primaryPurpose").value("DOCUMENT"))
                .andExpect(jsonPath("$.budgetWon").value(950000))
                .andReturn().getResponse().getContentAsString();
        assertThat(api).doesNotContain("purpose=DOCUMENT", "purpose=");

        mvc.perform(get("/api/recommendations")
                        .param("category", "STUDENT")
                        .param("budget", "950000")
                        .param("set", "ram:WANT:32"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.primaryPurpose").value("DOCUMENT"))
                .andExpect(jsonPath("$.recommendations[0].id").isNumber());
    }

    @Test
    void invalidNewConditionsShowErrorMessagesInsteadOfResult() throws Exception {
        String html = mvc.perform(get("/recommends/result")
                        .param("category", "NOPE")
                        .param("budget", "0")
                        .param("set", "weight:MUST:99"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("role=\"alert\"", "예산은 0원보다 커야 해요", "쓰는 일을 확인해 주세요")
                .doesNotContain("가장 잘 맞는 추천");
    }

    @Test
    void noResultSuggestionsUseNewConditionUrls() throws Exception {
        MvcResult result = mvc.perform(get("/recommends/result")
                        .param("category", "OFFICE")
                        .param("budget", "100000")
                        .param("set", "carry:MUST:HOME"))
                .andExpect(status().isOk())
                .andReturn();
        RecommendationResultPageModel page = (RecommendationResultPageModel) result.getModelAndView()
                .getModel().get("result");
        assertThat(page.a()).isNull();
        assertThat(page.proposals()).isNotEmpty();
        assertThat(page.proposals()).allSatisfy(card -> assertThat(card.resultUrl())
                .startsWith("/recommends/result?")
                .contains("category=OFFICE", "budget=", "set=carry:MUST:HOME")
                .doesNotContain("purpose=", "carry=HOME"));
        String html = result.getResponse().getContentAsString();
        assertThat(html).contains("이 조건으로 추천 보기", "/recommends/result?category=OFFICE");
    }

    @Test
    void detailLinksCarryNewConditionsAndDetailConnectsBackWithCanonicalQuery() throws Exception {
        MvcResult result = mvc.perform(get("/recommends/result")
                        .param("category", "OFFICE")
                        .param("budget", "950000")
                        .param("set", "ram:WANT:32"))
                .andExpect(status().isOk())
                .andReturn();
        RecommendationResultPageModel page = (RecommendationResultPageModel) result.getModelAndView()
                .getModel().get("result");
        assertThat(page.a()).isNotNull();
        String detailUrl = page.a().detailUrl();
        assertThat(detailUrl).startsWith("/laptops/" + page.a().id() + "?")
                .contains("category=OFFICE", "budget=950000", "set=ram:WANT:32")
                .doesNotContain("purpose=", "minRam=");
        String detailHtml = mvc.perform(get(URI.create(detailUrl)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(detailHtml).contains("내 조건으로 추천받기",
                        "/recommends?category=OFFICE", "budget=950000", "set=ram:WANT:32")
                .doesNotContain("/recommends?budget=950000&amp;purpose=");
    }

    @Test
    void resultShowsOneTimeUnmatchedMessageFromCookieAndClearsIt() throws Exception {
        String cookieValue = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                "[\"터치\",\"숫자 키패드\"]".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        MvcResult result = mvc.perform(get("/recommends/result")
                        .param("category", "STUDENT")
                        .param("budget", "1500000")
                        .cookie(new jakarta.servlet.http.Cookie("needs_unmatched", cookieValue)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(result.getResponse().getContentAsString())
                .contains("「터치」, 「숫자 키패드」는 아직 반영하지 못했어요.");
        assertThat(result.getResponse().getHeader("Set-Cookie"))
                .contains("needs_unmatched=", "Max-Age=0", "Path=/recommends");
        assertThat(result.getResponse().getContentAsString()).doesNotContain("needs_unmatched");
    }

    @Test
    void resultCardShowsRamExpandableLabelOnlyWhenUpgradeableAndAdjustsRamLowCaution() throws Exception {
        jdbc.update("update laptop set ram_size = 8, is_ram_replaceable = true where id = ?", aId);
        jdbc.update("update laptop set ram_size = 8, is_ram_replaceable = false where id = ?", bId);

        MvcResult result = mvc.perform(get("/recommends/result")
                        .param("category", "OFFICE")
                        .param("budget", "1500000"))
                .andExpect(status().isOk())
                .andReturn();
        RecommendationResultPageModel page = (RecommendationResultPageModel) result.getModelAndView()
                .getModel().get("result");
        assertThat(List.of(page.a().id(), page.b().id())).containsExactlyInAnyOrder(aId, bId);
        String html = result.getResponse().getContentAsString();
        assertThat(cardHtml(html, cardFor(page, aId)))
                .contains("확장 가능", "RAM 8GB가 부족하면 늘릴 수 있어요.");
        assertThat(cardHtml(html, cardFor(page, bId)))
                .doesNotContain("확장 가능")
                .contains("RAM 8GB는 부족할 수 있어요.");

        jdbc.update("update laptop set is_ram_replaceable = null where id = ?", bId);
        result = mvc.perform(get("/recommends/result")
                        .param("category", "OFFICE")
                        .param("budget", "1500000"))
                .andExpect(status().isOk())
                .andReturn();
        page = (RecommendationResultPageModel) result.getModelAndView().getModel().get("result");
        html = result.getResponse().getContentAsString();
        assertThat(page.a().ramUpgradeable() || page.b().ramUpgradeable()).isTrue();
        assertThat(cardHtml(html, cardFor(page, aId)))
                .contains("확장 가능", "RAM 8GB가 부족하면 늘릴 수 있어요.");
        assertThat(cardHtml(html, cardFor(page, bId)))
                .doesNotContain("확장 가능")
                .contains("RAM 8GB는 부족할 수 있어요.");
    }

    private static String cardFor(RecommendationResultPageModel page, long laptopId) {
        return page.a().id() == laptopId ? "pick-a" : "pick-b";
    }

    private static String cardHtml(String html, String cardId) {
        int start = html.indexOf("id=\"" + cardId + "\"");
        assertThat(start).isGreaterThanOrEqualTo(0);
        int end = html.indexOf("</article>", start);
        assertThat(end).isGreaterThan(start);
        return html.substring(start, end);
    }

    private long insertLaptop(String name, int price, String cpu, String gpu, int ram, int storage,
                              int screen, double weight, String os, String status, String family,
                              boolean fresh, String imageUrl) {
        OffsetDateTime checkedAt = fresh ? OffsetDateTime.now(ZoneOffset.UTC)
                : OffsetDateTime.parse("2020-01-01T00:00:00Z");
        String affiliateUrl = "https://link.coupang.com/a/" + name.substring(0, 1).toLowerCase();
        jdbc.update("""
                insert into laptop (name, manufacturer, image_url, price, cpu_manufacturer, cpu,
                    graphics_type, os, screen_size, resolution, brightness, refresh_rate, ram_size, ram_type,
                    is_ram_replaceable, tgp, thunderbolt_count, usbccount, usbacount, sd_card,
                    is_supports_pd_charging, battery_capacity, storage_capacity, storage_slot_count, weight,
                    price_checked_at, affiliate_url, affiliate_active, source_product_url, offer_status,
                    model_family, recommendation_reason, color_gamut)
                values (?, 'SAMSUNG', ?, ?, '인텔', ?, ?, ?, ?, '1920x1200', 300, 60, ?, 'LPDDR5X', true, 0, 1, 2, 1,
                    null, true, 55.0, ?, 1, ?, ?, ?, true,
                    'https://www.coupang.com/vp/products/123?itemId=4&vendorItemId=5', ?, ?, '내부 메모', 'sRGB 90%')
                """,
                name, imageUrl == null ? "/ui/laptop.svg" : imageUrl, price, cpu, gpu, os,
                screen, ram, storage, weight, checkedAt, affiliateUrl, status, family);
        return jdbc.queryForObject("select id from laptop where affiliate_url = ?", Long.class, affiliateUrl);
    }
}
