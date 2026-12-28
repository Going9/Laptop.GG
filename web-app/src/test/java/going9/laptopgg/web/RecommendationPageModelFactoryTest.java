package going9.laptopgg.web.view;

import going9.laptopgg.advice.AdviceService;
import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.recommendation.BenefitKind;
import going9.laptopgg.recommendation.BuyerNeeds;
import going9.laptopgg.recommendation.EnginePolicy;
import going9.laptopgg.recommendation.Fit;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.Note;
import going9.laptopgg.recommendation.OfferStatus;
import going9.laptopgg.recommendation.Pick;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.recommendation.Recommendation;
import going9.laptopgg.recommendation.Relaxation;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RecommendationPageModelFactoryTest {
    private final AdviceService advice = mock(AdviceService.class);
    private final PublicCatalog catalog = mock(PublicCatalog.class);
    private final RecommendationPageModelFactory factory = new RecommendationPageModelFactory(advice, catalog);

    @Test
    void formPageContainsSelectableRecommendationOptions() {
        RecommendationFormPageModel page = factory.formPage();

        assertThat(page.purposeOptions()).hasSize(Purpose.values().length);
        assertThat(page.carryOptions()).hasSize(3);
        assertThat(page.osOptions()).extracting(RecommendationFormPageModel.Option::label)
                .containsExactly("윈도우가 설치된 제품만", "윈도우를 따로 사서 설치할게요", "맥북도 괜찮아요");
        assertThat(page.priorityOptions()).hasSize(3);
        assertThat(page.budgetPresets()).isNotEmpty();
    }

    @Test
    void resultPageMapsPickAndBuildsAdjustments() {
        LaptopOffer offer = new LaptopOffer(1L, "추천 노트북", "FAM", 800_000,
                Instant.parse("2026-12-25T00:00:00Z"), "https://link.coupang.com/a/example",
                "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3", true,
                OfferStatus.AVAILABLE, "인텔", "Core Ultra 5 125H", "Intel Graphics", 0,
                "Windows 11 Home", 14, 300, 16, true, 512, 1, 1.2, 60.0, "sRGB 90%", null, null, null);
        Pick pick = new Pick(offer, 800_000L, false, Fit.SUFFICIENT,
                Map.of(Purpose.DOCUMENT, Fit.SUFFICIENT),
                List.of(new Note("PRIMARY_FIT_OK", "문서 작업에 충분해요."),
                        new Note("OS_INCLUDED", "윈도우가 포함되어 있어 바로 사용할 수 있어요."),
                        new Note("RAM_OK", "RAM이 16GB라 여러 프로그램을 함께 켜기에 무난해요."),
                        new Note("MOBILITY_OK", "무게가 1.2kg이라 가끔 들고 다니기 부담이 적어요."),
                        new Note("BATTERY_OK", "배터리가 오래가요.")),
                List.of(), List.of(), List.of(), 80.0);
        when(advice.engineOffers()).thenReturn(List.of(offer));
        when(advice.recommend(any(BuyerNeeds.class), any())).thenReturn(new Recommendation(
                Optional.of(pick), Optional.empty(), Map.of(), List.of(), Optional.empty()));
        when(advice.eligible(offer)).thenReturn(true);
        when(catalog.cardsByIds(List.of(1L))).thenReturn(Map.of(1L, new PublicCatalogCard(
                1L, "추천 노트북", "/a.svg", 800_000, "Core Ultra 5 125H", 16, 512,
                Instant.parse("2026-12-25T00:00:00Z"), "1920x1200")));
        NeedsForm form = new NeedsForm();
        form.setBudget("1000000");
        form.setPurpose("DOCUMENT");

        RecommendationResultPageModel page = factory.resultPage(form);

        assertThat(page.errors()).isEmpty();
        assertThat(page.a()).isNotNull();
        assertThat(page.a().name()).isEqualTo("추천 노트북");
        assertThat(page.a().totalCostWon()).isEqualTo(800_000L);
        assertThat(page.a().affiliateUrl()).isEqualTo("https://link.coupang.com/a/example");
        assertThat(page.a().detailUrl()).isEqualTo(
                "/laptops/1?budget=1000000&purpose=DOCUMENT&carry=SOMETIMES&os=WINDOWS_PREINSTALLED&priority=BALANCED");
        assertThat(page.selectedPurposes()).containsExactly("DOCUMENT");
        assertThat(page.a().fits()).filteredOn(fit -> fit.purpose().equals("DOCUMENT"))
                .singleElement()
                .satisfies(fit -> {
                    assertThat(fit.choiceLabel()).isEqualTo("문서·강의");
                    assertThat(fit.fitLabel()).isEqualTo("충분");
                });
        assertThat(page.a().reasons()).extracting(NoteView::code)
                .containsExactly("RAM_OK", "MOBILITY_OK", "BATTERY_OK");
        assertThat(page.b()).isNull();
        assertThat(page.noResultReasons()).isEmpty();
        assertThat(page.adjustments()).isEmpty();
    }

    @Test
    void resultPageShowsBadgeAndAdviceForEveryAlternativeKind() {
        LaptopOffer offer = new LaptopOffer(1L, "추천 노트북", "FAM", 1_000_000,
                Instant.parse("2026-12-25T00:00:00Z"), "https://link.coupang.com/a/example",
                "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3", true,
                OfferStatus.AVAILABLE, "인텔", "Core Ultra 5 125H", "Intel Graphics", 0,
                "Windows 11 Home", 14, 300, 16, true, 512, 1, 1.2, 60.0, "sRGB 90%", null, null, null);
        LaptopOffer other = new LaptopOffer(2L, "다른 노트북", "FAM2", 1_200_000,
                Instant.parse("2026-12-25T00:00:00Z"), "https://link.coupang.com/a/other",
                "https://www.coupang.com/vp/products/2?itemId=2&vendorItemId=3", true,
                OfferStatus.AVAILABLE, "인텔", "Core Ultra 5 125H", "Intel Graphics", 0,
                "Windows 11 Home", 14, 300, 16, true, 512, 1, 1.2, 60.0, "sRGB 90%", null, null, null);
        Pick a = new Pick(offer, 1_000_000L, false, Fit.SUFFICIENT,
                Map.of(Purpose.VIDEO_EDIT, Fit.SUFFICIENT), List.of(), List.of(), List.of(), List.of(), 80.0);
        Pick b = new Pick(other, 1_200_000L, false, Fit.SUFFICIENT,
                Map.of(Purpose.VIDEO_EDIT, Fit.SUFFICIENT), List.of(), List.of(), List.of(), List.of(), 80.0);
        when(advice.engineOffers()).thenReturn(List.of(offer, other));
        when(advice.eligible(offer)).thenReturn(true);
        when(advice.eligible(other)).thenReturn(true);
        when(catalog.cardsByIds(any())).thenReturn(Map.of(
                1L, new PublicCatalogCard(1L, "추천 노트북", "/a.svg", 1_000_000, "Core Ultra 5 125H",
                        16, 512, Instant.parse("2026-12-25T00:00:00Z"), "1920x1200"),
                2L, new PublicCatalogCard(2L, "다른 노트북", "/b.svg", 1_200_000, "Core Ultra 5 125H",
                        16, 512, Instant.parse("2026-12-25T00:00:00Z"), "1920x1200")));
        NeedsForm form = new NeedsForm();
        form.setBudget("150");
        form.setPurpose("VIDEO_EDIT");
        form.setCarry("DAILY");
        form.setOs(List.of("WINDOWS_PREINSTALLED"));

        Map<BenefitKind, String> badges = Map.of(
                BenefitKind.CHEAPER, "B 더 저렴한 선택",
                BenefitKind.SERVICE, "B AS가 편한 선택",
                BenefitKind.LIGHTER, "B 더 가벼운 선택",
                BenefitKind.FASTER, "B 그래픽이 더 강한 선택",
                BenefitKind.RAM, "B RAM이 더 넉넉한 선택",
                BenefitKind.BATTERY, "B 배터리가 더 큰 선택",
                BenefitKind.BIGGER_SCREEN, "B 화면이 더 큰 선택",
                BenefitKind.BETTER_DISPLAY, "B 화면이 더 좋은 선택");
        Map<BenefitKind, String> adviceText = Map.of(
                BenefitKind.CHEAPER, "가격을 아끼려면 B, 아니면 A가 맞아요.",
                BenefitKind.SERVICE, "AS가 편한 제품을 원하면 B, 아니면 A가 맞아요.",
                BenefitKind.LIGHTER, "매일 들고 다니면 B, 주로 집이면 A가 맞아요.",
                BenefitKind.FASTER, "영상 편집에 더 좋은 그래픽을 원하면 B, 아니면 A가 맞아요.",
                BenefitKind.RAM, "넉넉한 RAM을 원하면 B, 아니면 A가 맞아요.",
                BenefitKind.BATTERY, "배터리가 더 오래가면 좋으면 B, 아니면 A가 맞아요.",
                BenefitKind.BIGGER_SCREEN, "화면이 더 큰 제품을 원하면 B, 아니면 A가 맞아요.",
                BenefitKind.BETTER_DISPLAY, "화면이 더 좋은 제품을 원하면 B, 아니면 A가 맞아요.");
        for (BenefitKind kind : BenefitKind.values()) {
            when(advice.recommend(any(BuyerNeeds.class), any())).thenReturn(new Recommendation(
                    Optional.of(a), Optional.of(b), Map.of(), List.of(), Optional.empty(), Optional.of(kind)));
            RecommendationResultPageModel page = factory.resultPage(form);
            assertThat(page.aBadge()).isEqualTo("A 가장 잘 맞는 추천");
            assertThat(page.bBadge()).isEqualTo(badges.get(kind));
            assertThat(page.differenceBand().extraCostLabel()).isEqualTo("B는 200,000원 더 내면");
            assertThat(page.differenceBand().advice()).isEqualTo(adviceText.get(kind));
        }

        when(advice.recommend(any(BuyerNeeds.class), any())).thenReturn(new Recommendation(
                Optional.of(a), Optional.of(new Pick(other, 800_000L, false, Fit.SUFFICIENT,
                        Map.of(Purpose.VIDEO_EDIT, Fit.SUFFICIENT), List.of(), List.of(), List.of(), List.of(), 80.0)),
                Map.of(), List.of(), Optional.empty(), Optional.of(BenefitKind.CHEAPER)));
        RecommendationResultPageModel cheaper = factory.resultPage(form);
        assertThat(cheaper.differenceBand().extraCostLabel()).isEqualTo("B는 200,000원 아끼는 대신");

        when(advice.recommend(any(BuyerNeeds.class), any())).thenReturn(new Recommendation(
                Optional.of(a), Optional.of(a), Map.of(), List.of(), Optional.empty(),
                Optional.of(BenefitKind.CHEAPER)));
        RecommendationResultPageModel same = factory.resultPage(form);
        assertThat(same.differenceBand().extraCostLabel()).isEqualTo("B는 같은 가격에");
    }

    @Test
    void resultPageShowsValidationErrors() {
        NeedsForm form = new NeedsForm();
        form.setBudget("0");

        RecommendationResultPageModel page = factory.resultPage(form);

        assertThat(page.a()).isNull();
        assertThat(page.errors()).anyMatch(error -> error.contains("예산"));
    }

    @Test
    void cheaperTradeoffSentenceNamesTheProductAndPrice() {
        LaptopOffer offer = new LaptopOffer(1L, "추천 노트북", "FAM", 1_200_000,
                Instant.parse("2026-12-25T00:00:00Z"), "https://link.coupang.com/a/example",
                "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3", true,
                OfferStatus.AVAILABLE, "인텔", "Core Ultra 5 125H", "Intel Graphics", 0,
                "Windows 11 Home", 14, 300, 16, true, 512, 1, 1.2, 60.0, "sRGB 100%", null, null, null);
        LaptopOffer cheaper = new LaptopOffer(2L, "HP 14-EP0312STU", "FAM2", 877_280,
                Instant.parse("2026-12-25T00:00:00Z"), "https://link.coupang.com/a/cheap",
                "https://www.coupang.com/vp/products/2?itemId=2&vendorItemId=3", true,
                OfferStatus.AVAILABLE, "인텔", "i5-1334U", "Intel Graphics", 0,
                "Windows 11 Home", 14, 300, 16, true, 256, 1, 1.4, 41.0, "sRGB 62.5%", null, null, null);
        Pick pick = new Pick(offer, 1_200_000L, false, Fit.SUFFICIENT,
                Map.of(Purpose.DOCUMENT, Fit.SUFFICIENT), List.of(), List.of(), List.of(), List.of(), 80.0);
        going9.laptopgg.recommendation.Relaxation tradeoff =
                new going9.laptopgg.recommendation.Relaxation(
                        going9.laptopgg.recommendation.Relaxation.Kind.SECONDARY_PURPOSE,
                        "VIDEO_EDIT", 2L, 877_280L);
        when(advice.engineOffers()).thenReturn(List.of(offer, cheaper));
        when(advice.recommend(any(BuyerNeeds.class), any())).thenReturn(new Recommendation(
                Optional.of(pick), Optional.empty(), Map.of(), List.of(), Optional.of(tradeoff)));
        when(advice.eligible(offer)).thenReturn(true);
        when(catalog.cardsByIds(List.of(1L))).thenReturn(Map.of(1L, new PublicCatalogCard(
                1L, "추천 노트북", "/a.svg", 1_200_000, "Core Ultra 5 125H", 16, 512,
                Instant.parse("2026-12-25T00:00:00Z"), "1920x1200")));
        NeedsForm form = new NeedsForm();
        form.setBudget("150");
        form.setPurpose("DOCUMENT");
        form.setAlso(List.of("VIDEO_EDIT"));
        form.setCarry("HOME");
        form.setOs(List.of("WINDOWS_PREINSTALLED"));

        RecommendationResultPageModel page = factory.resultPage(form);

        assertThat(page.cheaperTradeoff()).isNotNull();
        assertThat(page.cheaperTradeoff().label())
                .isEqualTo("영상 편집을 빼면 HP 14-EP0312STU, 877,280원까지 내려가요.");
        assertThat(page.cheaperTradeoff().resultUrl()).isNotNull();
    }

    @Test
    void secondaryPurposeDropSuggestionUsesExistingLabelAndRemovesOnlyThatAlso() {
        Relaxation relaxation = new Relaxation(
                Relaxation.Kind.SECONDARY_PURPOSE, "HEAVY_GAME", 8612L, 1_169_000L);
        when(advice.engineOffers()).thenReturn(List.of());
        when(advice.recommend(any(BuyerNeeds.class), any())).thenReturn(new Recommendation(
                Optional.empty(), Optional.empty(), Map.of(), List.of(relaxation), Optional.empty()));
        NeedsForm form = new NeedsForm();
        form.setBudget("1700000");
        form.setPurpose("CODING");
        form.setAlso(List.of("PHOTO_DESIGN", "HEAVY_GAME"));
        form.setCarry("SOMETIMES");
        form.setOs(List.of("WINDOWS_PREINSTALLED"));

        RecommendationResultPageModel page = factory.resultPage(form);

        assertThat(page.errors()).isEmpty();
        assertThat(page.a()).isNull();
        assertThat(page.relaxations()).hasSize(1);
        RelaxationSuggestionView suggestion = page.relaxations().get(0);
        assertThat(suggestion.shortLabel()).isEqualTo("고사양 게임 빼기");
        assertThat(suggestion.resultUrl())
                .contains("also=PHOTO_DESIGN")
                .doesNotContain("also=HEAVY_GAME");
    }

    @Test
    void selfInstallAndRaiseBudgetRelaxationAppliesBothConditionsAndUsesActualAmountWithContext() {
        Relaxation relaxation = new Relaxation(
                Relaxation.Kind.ALLOW_SELF_INSTALL_AND_RAISE_BUDGET, "1599000", 8367L, 1_599_000L);
        when(advice.engineOffers()).thenReturn(List.of());
        when(advice.recommend(any(BuyerNeeds.class), any())).thenReturn(new Recommendation(
                Optional.empty(), Optional.empty(), Map.of(), List.of(relaxation), Optional.empty()));
        NeedsForm form = new NeedsForm();
        form.setBudget("150");
        form.setPurpose("VIDEO_EDIT");
        form.setCarry("HOME");
        form.setOs(List.of("WINDOWS_PREINSTALLED"));

        RecommendationResultPageModel page = factory.resultPage(form);

        assertThat(page.errors()).isEmpty();
        RelaxationSuggestionView suggestion = page.relaxations().get(0);
        assertThat(suggestion.shortLabel()).isEqualTo("직접 설치하고 예산 올리기");
        assertThat(suggestion.resultUrl())
                .contains("budget=1599000", "os=WINDOWS_PREINSTALLED", "os=WINDOWS_SELF_INSTALL");

        form.setLicense("true");
        page = factory.resultPage(form);
        assertThat(page.relaxations().get(0).amountText()).isEqualTo("1,599,000원");

        form.setLicense("false");
        when(advice.policy()).thenReturn(new EnginePolicy(Duration.ofHours(48), 100_000));
        page = factory.resultPage(form);
        assertThat(page.relaxations().get(0).amountText()).isEqualTo("1,599,000원");
    }

    @Test
    void resultHidesPhotoColorCautionUnlessPhotoOrVideoPurposeIsSelected() {
        LaptopOffer offer = new LaptopOffer(1L, "추천 노트북", "FAM", 800_000,
                Instant.parse("2026-12-25T00:00:00Z"), "https://link.coupang.com/a/example",
                "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3", true,
                OfferStatus.AVAILABLE, "인텔", "Core Ultra 5 125H", "Intel Graphics", 0,
                "Windows 11 Home", 14, 300, 16, true, 512, 1, 1.2, 60.0, "sRGB 62.5%", null, null, null);
        Pick pick = new Pick(offer, 800_000L, false, Fit.SUFFICIENT,
                Map.of(Purpose.DOCUMENT, Fit.SUFFICIENT), List.of(),
                List.of(new Note("SRGB_LOW", "색 표현 범위가 좁아 사진 작업에는 맞지 않아요."),
                        new Note("RAM_LOW", "RAM이 8GB라 부족할 수 있어요.")),
                List.of(), List.of(), 80.0);
        when(advice.engineOffers()).thenReturn(List.of(offer));
        when(advice.recommend(any(BuyerNeeds.class), any())).thenReturn(new Recommendation(
                Optional.of(pick), Optional.empty(), Map.of(), List.of(), Optional.empty()));
        when(advice.eligible(offer)).thenReturn(true);
        when(catalog.cardsByIds(List.of(1L))).thenReturn(Map.of(1L, new PublicCatalogCard(
                1L, "추천 노트북", "/a.svg", 800_000, "Core Ultra 5 125H", 16, 512,
                Instant.parse("2026-12-25T00:00:00Z"), "1920x1200")));
        NeedsForm form = new NeedsForm();
        form.setBudget("1000000");
        form.setPurpose("DOCUMENT");
        form.setCarry("HOME");
        form.setOs(List.of("WINDOWS_PREINSTALLED"));

        RecommendationResultPageModel document = factory.resultPage(form);

        assertThat(document.a().cautions()).extracting(NoteView::code)
                .containsExactly("RAM_LOW");

        form.setPurpose("PHOTO_DESIGN");
        RecommendationResultPageModel photo = factory.resultPage(form);

        assertThat(photo.a().cautions()).extracting(NoteView::code)
                .containsExactly("SRGB_LOW", "RAM_LOW");
    }
}
