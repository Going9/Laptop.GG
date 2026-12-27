package going9.laptopgg.web;

import going9.laptopgg.catalog.DisplayColor;
import going9.laptopgg.catalog.LaptopDetail;
import going9.laptopgg.catalog.LaptopDetailPageData;
import going9.laptopgg.catalog.LaptopDetailService;
import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.comment.CommentModels;
import going9.laptopgg.comment.CommentService;
import going9.laptopgg.recommendation.Assessment;
import going9.laptopgg.recommendation.Fit;
import going9.laptopgg.recommendation.Purpose;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LaptopDetailPageRenderingTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LaptopDetailService detailService;

    @MockitoBean
    private CommentService commentService;

    @Test
    void laptopDetailPageRendersCommentCreateListEditAndDeleteSurface() throws Exception {
        when(detailService.getPage(10L)).thenReturn(pageData(detail(10L, 1_490_000, 0)));
        when(commentService.listByLaptop(10L)).thenReturn(
                List.of(new CommentModels.CommentResult(1L, "iggy", "좋아요")));

        String html = mockMvc.perform(get("/laptops/10"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains(
                "사용자 의견",
                "댓글 남기기",
                "좋아요",
                "comment-action",
                "/comments/1/edit",
                "/comments/1/delete");
        assertThat(countOccurrences(html, "name=\"laptopId\"")).isEqualTo(1);
    }

    @Test
    void laptopDetailPageRendersUnknownPriceFallback() throws Exception {
        when(detailService.getPage(11L)).thenReturn(pageData(detail(11L, null, 0)));
        when(commentService.listByLaptop(11L)).thenReturn(List.of());

        String html = mockMvc.perform(get("/laptops/11"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("가격 확인 불가");
    }

    @Test
    void activeOfferShowsAffiliateDisclosureAndNeverLegacyPurchaseLink() throws Exception {
        LaptopDetail base = detail(12L, 1_490_000, 0);
        LaptopDetail result = new LaptopDetail(
                base.id(), base.name(), base.imageUrl(), base.manufacturer(), base.price(),
                base.cpuManufacturer(), base.cpu(), base.os(), base.screenSize(), base.resolution(),
                base.brightness(), base.refreshRate(), base.ramSize(), base.ramType(), base.isRamReplaceable(),
                base.graphicsType(), base.tgp(), base.thunderboltCount(), base.usbCCount(), base.usbACount(),
                base.sdCard(), base.isSupportsPdCharging(), base.batteryCapacity(), base.storageCapacity(),
                base.storageSlotCount(), base.weight(), "https://link.coupang.com/a/test123",
                base.displayColor(), true, "2026-12-22", true);
        when(detailService.getPage(12L)).thenReturn(pageData(result));
        when(commentService.listByLaptop(12L)).thenReturn(List.of());

        String html = mockMvc.perform(get("/laptops/12"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("https://link.coupang.com/a/test123", "쿠팡에서 보기", "일정액의 수수료",
                "sponsored noopener noreferrer", "datetime=\"2026-12-22\"", "12월 22일 확인",
                "detail-actions has-buy");
    }

    @Test
    void disabledOfferPreservesItsDetailButHasNoPurchaseDestination() throws Exception {
        LaptopDetail base = detail(13L, 1_490_000, 0);
        LaptopDetail result = new LaptopDetail(
                base.id(), base.name(), base.imageUrl(), base.manufacturer(), base.price(),
                base.cpuManufacturer(), base.cpu(), base.os(), base.screenSize(), base.resolution(),
                base.brightness(), base.refreshRate(), base.ramSize(), base.ramType(), base.isRamReplaceable(),
                base.graphicsType(), base.tgp(), base.thunderboltCount(), base.usbCCount(), base.usbACount(),
                base.sdCard(), base.isSupportsPdCharging(), base.batteryCapacity(), base.storageCapacity(),
                base.storageSlotCount(), base.weight(), null, base.displayColor(), true,
                null, false);
        when(detailService.getPage(13L)).thenReturn(pageData(result));
        when(commentService.listByLaptop(13L)).thenReturn(List.of());

        String html = mockMvc.perform(get("/laptops/13"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("테스트 노트북").doesNotContain("쿠팡에서 보기");
    }

    @Test
    void graphicsPowerLabelDistinguishesUnknownIntegratedAndDiscreteTgp() throws Exception {
        Long[] ids = {14L, 15L, 16L};
        Integer[] values = {null, 0, 140};
        String[] labels = {"확인 불가", "내장 그래픽", "140W"};
        for (int i = 0; i < ids.length; i++) {
            when(detailService.getPage(ids[i])).thenReturn(pageData(detail(ids[i], 1_490_000, values[i])));
            when(commentService.listByLaptop(ids[i])).thenReturn(List.of());
        }
        for (int i = 0; i < ids.length; i++) {
            String html = mockMvc.perform(get("/laptops/" + ids[i]))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            String expected = labels[i].equals("확인 불가") ? "확인되지 않았어요" : labels[i];
            assertThat(html).containsPattern(
                    "<dt class=\"spec-term\">그래픽 전력 정보</dt>\\s*<dd>\\s*"
                            + "<span class=\"spec-desc\">" + expected + "</span>");
        }
    }

    @Test
    void detailPageShowsColorGamutWithoutAccuracyEvidenceNotesOrSources() throws Exception {
        LaptopDetail base = detail(17L, 1_490_000, 0);
        LaptopDetail result = new LaptopDetail(
                base.id(), base.name(), base.imageUrl(), base.manufacturer(), base.price(),
                base.cpuManufacturer(), base.cpu(), base.os(), base.screenSize(), base.resolution(),
                base.brightness(), base.refreshRate(), base.ramSize(), base.ramType(), base.isRamReplaceable(),
                base.graphicsType(), base.tgp(), base.thunderboltCount(), base.usbCCount(), base.usbACount(),
                base.sdCard(), base.isSupportsPdCharging(), base.batteryCapacity(), base.storageCapacity(),
                base.storageSlotCount(), base.weight(), null,
                new DisplayColor("DCI-P3 100%", "https://example.com/spec", new BigDecimal("1"), "EQ",
                        "리뷰 매체 실측", "https://example.com/report", "패널 대조 메모"),
                false, null, false);
        when(detailService.getPage(17L)).thenReturn(pageData(result));
        when(commentService.listByLaptop(17L)).thenReturn(List.of());

        String html = mockMvc.perform(get("/laptops/17"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("DCI-P3 100%", "프로세서 · 인텔", "60Wh")
                .doesNotContain("패널 대조 메모", "https://example.com/spec", "색 사양 근거", "색 정확도",
                        "미확인", "프로세서 제조사", "ΔE", "리뷰 매체 실측", "https://example.com/report");
    }

    @Test
    void detailShowsPurposeFitsAndRelatedProducts() throws Exception {
        LaptopDetail base = detail(18L, 1_490_000, 0);
        Assessment assessment = new Assessment(
                Map.of(Purpose.DOCUMENT, Fit.SUFFICIENT, Purpose.CODING, Fit.POSSIBLE,
                        Purpose.HEAVY_GAME, Fit.INSUFFICIENT),
                4, 1, List.of());
        PublicCatalogCard family = new PublicCatalogCard(19L, "패밀리 구성", "/a.svg", 1_590_000,
                "Core Ultra 7", 32, 1024, Instant.parse("2026-12-25T00:00:00Z"), "1920x1200");
        PublicCatalogCard similar = new PublicCatalogCard(20L, "비슷한 노트북", "/b.svg", 1_400_000,
                "Ryzen 7", 16, 512, Instant.parse("2026-12-25T00:00:00Z"), "1920x1200");
        LaptopDetailPageData data = new LaptopDetailPageData(
                base, List.of(), Instant.parse("2026-12-25T00:00:00Z"), assessment,
                List.of(family), List.of(similar), List.of());
        when(detailService.getPage(18L)).thenReturn(data);
        when(commentService.listByLaptop(18L)).thenReturn(List.of());

        String html = mockMvc.perform(get("/laptops/18"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("용도별 판정", "class=\"judge\"", "문서 작업", "충분", "코딩", "가능", "고사양 게임", "부족",
                "같은 모델의 다른 구성", "패밀리 구성",
                "비슷한 제품", "비슷한 노트북")
                .doesNotContain("이런 분께 맞아요", "할 수는 있지만 여유가 적어요", "이런 분께는 맞지 않아요",
                        "fit-summary", "fit-column", "감수할 점", "고사양 게임에는 성능이 부족해요.",
                        "근거와 확인 시점", "evidence-panel", "evidence-list");
    }

    @Test
    void fitSummaryShowsOnlyNonEmptyGroupsAndSeparatesPossibleFromSufficient() throws Exception {
        when(detailService.getPage(21L)).thenReturn(pageData(detail(21L, 1_490_000, 0),
                new Assessment(Map.of(Purpose.DOCUMENT, Fit.SUFFICIENT), 4, 1, List.of())));
        when(detailService.getPage(22L)).thenReturn(pageData(detail(22L, 1_490_000, 0),
                new Assessment(Map.of(Purpose.DOCUMENT, Fit.POSSIBLE), 4, 1, List.of())));
        when(detailService.getPage(23L)).thenReturn(pageData(detail(23L, 1_490_000, 0),
                new Assessment(Map.of(Purpose.DOCUMENT, Fit.INSUFFICIENT), 4, 1, List.of())));
        when(detailService.getPage(24L)).thenReturn(pageData(detail(24L, 1_490_000, 0),
                new Assessment(Map.of(), 4, 1, List.of())));
        for (long id = 21L; id <= 24L; id++) {
            when(commentService.listByLaptop(id)).thenReturn(List.of());
        }

        String sufficient = mockMvc.perform(get("/laptops/21"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(sufficient).contains("용도별 판정", "class=\"judge\"", "문서 작업", "충분", "fit-sufficient")
                .doesNotContain("이런 분께 맞아요", "할 수는 있지만 여유가 적어요", "이런 분께는 맞지 않아요",
                        "fit-summary", "fit-column");

        String possible = mockMvc.perform(get("/laptops/22"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(possible).contains("용도별 판정", "class=\"judge\"", "문서 작업", "가능", "fit-possible")
                .doesNotContain("이런 분께 맞아요", "할 수는 있지만 여유가 적어요", "이런 분께는 맞지 않아요",
                        "fit-summary", "fit-column");

        String insufficient = mockMvc.perform(get("/laptops/23"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(insufficient).contains("용도별 판정", "class=\"judge\"", "문서 작업", "부족", "fit-insufficient")
                .doesNotContain("이런 분께 맞아요", "할 수는 있지만 여유가 적어요", "이런 분께는 맞지 않아요",
                        "fit-summary", "fit-column");

        String empty = mockMvc.perform(get("/laptops/24"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(empty).contains("용도별 판정", "class=\"judge\"", "확인 필요")
                .doesNotContain("fit-summary", "fit-column");
    }

    @Test
    void freedosDetailShowsWindowsCostSeparateInTopPriceAndHidesUnavailableStickyBar() throws Exception {
        when(detailService.getPage(25L)).thenReturn(pageData(detailWithOs(25L, "프리도스")));
        when(commentService.listByLaptop(25L)).thenReturn(List.of());

        String html = mockMvc.perform(get("/laptops/25"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(countOccurrences(html, "윈도우 직접 설치 필요")).isEqualTo(1);
        assertThat(html).contains("price-note").doesNotContain("sticky-note", "detail-sticky-bar",
                "구매하러 가기");
    }

    @Test
    void windowsMacAndUnknownOsDoNotShowWindowsCostSeparateNote() throws Exception {
        for (long id = 26L; id <= 32L; id++) {
            String os = switch ((int) id) {
                case 26 -> "윈도우 11 홈";
                case 27 -> "macOS Tahoe";
                case 28 -> "ChromeOS";
                case 29 -> "Linux";
                case 30 -> "Windows 미포함";
                case 31 -> "알 수 없음";
                default -> null;
            };
            when(detailService.getPage(id)).thenReturn(pageData(detailWithOs(id, os)));
            when(commentService.listByLaptop(id)).thenReturn(List.of());

            String html = mockMvc.perform(get("/laptops/" + id))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            assertThat(html).as("os " + os).doesNotContain("윈도우 직접 설치 필요");
        }
    }

    @Test
    void directDetailHasNoRecommendationBackLinkAndKeepsCanonicalUrl() throws Exception {
        when(detailService.getPage(10L)).thenReturn(pageData(detail(10L, 1_490_000, 0)));
        when(commentService.listByLaptop(10L)).thenReturn(List.of());

        String html = mockMvc.perform(get("/laptops/10"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).doesNotContain("추천 결과로 돌아가기")
                .contains("<link rel=\"canonical\" href=\"https://laptopgg.com/laptops/10\">",
                        "href=\"/recommends\"",
                        "내 조건으로 추천받기");
    }

    @Test
    void validConditionsAddReturnAndRecommendLinksWithoutChangingCanonicalUrl() throws Exception {
        when(detailService.getPage(10L)).thenReturn(pageData(detail(10L, 1_490_000, 0)));
        when(commentService.listByLaptop(10L)).thenReturn(List.of());

        MvcResult result = mockMvc.perform(get("/laptops/10")
                        .param("budget", "120")
                        .param("purpose", "DOCUMENT")
                        .param("also", "LIGHT_GAME")
                        .param("carry", "DAILY")
                        .param("os", "WINDOWS_PREINSTALLED", "MACOS")
                        .param("priority", "PORTABILITY")
                        .param("license", "true")
                        .param("charger", "true")
                        .param("maxWeight", "1.5")
                        .param("minRam", "16")
                        .param("ramUpgrade", "true")
                        .param("minStorage", "512")
                        .param("minScreen", "14")
                        .param("maxScreen", "16")
                        .param("must", "weight", "ram"))
                .andExpect(status().isOk())
                .andReturn();
        String html = result.getResponse().getContentAsString().replace("&amp;", "&");

        assertThat(html).contains(
                "<link rel=\"canonical\" href=\"https://laptopgg.com/laptops/10\">",
                "추천 결과로 돌아가기",
                "href=\"/recommends/result?budget=120&purpose=DOCUMENT&also=LIGHT_GAME&carry=DAILY&os=WINDOWS_PREINSTALLED&os=MACOS&license=true&priority=PORTABILITY&charger=true&maxWeight=1.5&minRam=16&ramUpgrade=true&minStorage=512&minScreen=14&maxScreen=16&must=weight&must=ram\"",
                "href=\"/recommends?budget=120&purpose=DOCUMENT&also=LIGHT_GAME&carry=DAILY&os=WINDOWS_PREINSTALLED&os=MACOS&license=true&priority=PORTABILITY&charger=true&maxWeight=1.5&minRam=16&ramUpgrade=true&minStorage=512&minScreen=14&maxScreen=16&must=weight&must=ram\"");
    }

    @Test
    void invalidOrUnrelatedDetailQueryKeepsDirectLinksAndDoesNotReflectArbitraryUrl() throws Exception {
        when(detailService.getPage(10L)).thenReturn(pageData(detail(10L, 1_490_000, 0)));
        when(commentService.listByLaptop(10L)).thenReturn(List.of());

        for (String query : List.of(
                "budget=abc&purpose=DOCUMENT",
                "purpose=NOPE&budget=120",
                "budget=120&purpose=DOCUMENT&also=CODING&also=PHOTO_DESIGN&also=VIDEO_EDIT&also=LIGHT_GAME",
                "from=text&ask=OS&returnUrl=https://evil.example/return")) {
            String html = mockMvc.perform(get(URI.create("/laptops/10?" + query)))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            assertThat(html).as(query)
                    .doesNotContain("추천 결과로 돌아가기", "evil.example", "/recommends/result?")
                    .contains("href=\"/recommends\"");
        }
    }

    @Test
    void detailCautionsUseGeneralCautionsAndHideWhenEmpty() throws Exception {
        LaptopDetail base = detail(19L, 1_490_000, 0);
        LaptopDetailPageData withCautions = new LaptopDetailPageData(
                base, List.of(), Instant.parse("2026-12-25T00:00:00Z"),
                new Assessment(Map.of(Purpose.DOCUMENT, Fit.SUFFICIENT, Purpose.HEAVY_GAME, Fit.INSUFFICIENT),
                        3, 1, List.of()),
                List.of(), List.of(),
                List.of(new going9.laptopgg.recommendation.Note("RAM_LOW",
                        "RAM이 8GB라 여러 프로그램을 함께 켜면 부족할 수 있어요.")));
        when(detailService.getPage(19L)).thenReturn(withCautions);
        when(commentService.listByLaptop(19L)).thenReturn(List.of());
        String html = mockMvc.perform(get("/laptops/19"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("감수할 점", "caution-list", "fill=\"#8A4B00\"",
                "RAM이 8GB라 여러 프로그램을 함께 켜면 부족할 수 있어요.")
                .doesNotContain("caution-mark", "고사양 게임에는 성능이 부족해요.");
    }

    @Test
    void storageSlotLabelShowsTotalCountIncludingBaseSsdAndUnknownFallback() throws Exception {
        Long[] ids = {33L, 34L, 35L};
        Integer[] counts = {1, 2, null};
        String[] labels = {"총 1개", "총 2개", "확인되지 않았어요"};
        for (int i = 0; i < ids.length; i++) {
            when(detailService.getPage(ids[i])).thenReturn(pageData(detailWithStorageSlotCount(ids[i], counts[i])));
            when(commentService.listByLaptop(ids[i])).thenReturn(List.of());
        }
        for (int i = 0; i < ids.length; i++) {
            String html = mockMvc.perform(get("/laptops/" + ids[i]))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(html).as("slot count " + counts[i])
                    .containsPattern("<dt class=\"spec-term\">저장 슬롯</dt>\\s*<dd>\\s*"
                            + "<span class=\"spec-desc\">" + labels[i] + "</span>")
                    .doesNotContain("추가 저장 슬롯");
        }
    }

    private static LaptopDetail detailWithStorageSlotCount(long id, Integer storageSlotCount) {
        LaptopDetail base = detail(id, 1_490_000, 0);
        return new LaptopDetail(
                base.id(), base.name(), base.imageUrl(), base.manufacturer(), base.price(),
                base.cpuManufacturer(), base.cpu(), base.os(), base.screenSize(), base.resolution(),
                base.brightness(), base.refreshRate(), base.ramSize(), base.ramType(), base.isRamReplaceable(),
                base.graphicsType(), base.tgp(), base.thunderboltCount(), base.usbCCount(), base.usbACount(),
                base.sdCard(), base.isSupportsPdCharging(), base.batteryCapacity(), base.storageCapacity(),
                storageSlotCount, base.weight(), base.affiliateUrl(), base.displayColor(),
                base.affiliateManaged(), base.affiliatePriceDate(), base.affiliatePriceFresh());
    }

    private static long countOccurrences(String text, String needle) {
        long count = 0;
        int index = 0;
        while ((index = text.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }

    @Test
    void stalePriceDetailOmitsProductJsonLdAndKeepsHeadMetadata() throws Exception {
        LaptopDetail base = detail(36L, 1_490_000, 0);
        LaptopDetail stale = new LaptopDetail(
                base.id(), base.name(), base.imageUrl(), base.manufacturer(), base.price(),
                base.cpuManufacturer(), base.cpu(), base.os(), base.screenSize(), base.resolution(),
                base.brightness(), base.refreshRate(), base.ramSize(), base.ramType(), base.isRamReplaceable(),
                base.graphicsType(), base.tgp(), base.thunderboltCount(), base.usbCCount(), base.usbACount(),
                base.sdCard(), base.isSupportsPdCharging(), base.batteryCapacity(), base.storageCapacity(),
                base.storageSlotCount(), base.weight(), null, base.displayColor(), true,
                "2026-12-20", false, true, "가격 확인이 오래되었어요.");
        when(detailService.getPage(36L)).thenReturn(pageData(stale));
        when(commentService.listByLaptop(36L)).thenReturn(List.of());

        String html = mockMvc.perform(get("/laptops/36"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html)
                .doesNotContain("application/ld+json")
                .contains("<title>테스트 노트북 사양·확인 가격 | LaptopGG</title>",
                        "<meta name=\"description\" content=\"테스트 노트북 · Core Ultra · 메모리 16GB · 저장공간 512GB\">",
                        "<link rel=\"canonical\" href=\"https://laptopgg.com/laptops/36\">",
                        "property=\"og:title\" content=\"테스트 노트북 사양·확인 가격 | LaptopGG\"",
                        "property=\"og:description\" content=\"테스트 노트북 · Core Ultra · 메모리 16GB · 저장공간 512GB\"",
                        "property=\"og:url\" content=\"https://laptopgg.com/laptops/36\"",
                        "property=\"og:type\" content=\"product\"");
    }

    private static LaptopDetailPageData pageData(LaptopDetail detail) {
        return pageData(detail, new Assessment(Map.of(Purpose.DOCUMENT, Fit.SUFFICIENT), 4, 1, List.of()));
    }

    private static LaptopDetailPageData pageData(LaptopDetail detail, Assessment assessment) {
        return new LaptopDetailPageData(detail, List.of(), null, assessment,
                List.of(), List.of(), List.of());
    }

    private static LaptopDetail detailWithOs(long id, String os) {
        LaptopDetail base = detail(id, 1_490_000, 0);
        return new LaptopDetail(
                base.id(), base.name(), base.imageUrl(), base.manufacturer(), base.price(),
                base.cpuManufacturer(), base.cpu(), os, base.screenSize(), base.resolution(),
                base.brightness(), base.refreshRate(), base.ramSize(), base.ramType(), base.isRamReplaceable(),
                base.graphicsType(), base.tgp(), base.thunderboltCount(), base.usbCCount(), base.usbACount(),
                base.sdCard(), base.isSupportsPdCharging(), base.batteryCapacity(), base.storageCapacity(),
                base.storageSlotCount(), base.weight(), base.affiliateUrl(), base.displayColor(),
                base.affiliateManaged(), base.affiliatePriceDate(), base.affiliatePriceFresh());
    }

    private static LaptopDetail detail(long id, Integer price, Integer tgp) {
        return new LaptopDetail(
                id, "테스트 노트북", "https://example.com/laptop.jpg", "테스트",
                price, "인텔", "Core Ultra",
                "윈도우 11 홈", 14, "1920x1200", 300, 60, 16, "LPDDR5X", false, "Intel Graphics",
                tgp, 1, 2, 1, null, true, 60.0, 512, 1, 1.2,
                null, new DisplayColor(), false, null, false);
    }
}
