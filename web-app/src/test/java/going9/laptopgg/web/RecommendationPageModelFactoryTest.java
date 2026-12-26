package going9.laptopgg.web.view;

import going9.laptopgg.advice.AdviceService;
import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.recommendation.Assessment;
import going9.laptopgg.recommendation.BuyerNeeds;
import going9.laptopgg.recommendation.EnginePolicy;
import going9.laptopgg.recommendation.Fit;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.Note;
import going9.laptopgg.recommendation.OfferStatus;
import going9.laptopgg.recommendation.Pick;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.recommendation.Recommendation;
import going9.laptopgg.recommendation.RecommendationEngine;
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
    private final RecommendationEngine engine = mock(RecommendationEngine.class);
    private final RecommendationPageModelFactory factory = new RecommendationPageModelFactory(advice, catalog, engine);

    @Test
    void formPageContainsSelectableRecommendationOptions() {
        RecommendationFormPageModel page = factory.formPage();

        assertThat(page.purposeOptions()).hasSize(Purpose.values().length);
        assertThat(page.carryOptions()).hasSize(3);
        assertThat(page.osOptions()).extracting(RecommendationFormPageModel.Option::label)
                .containsExactly("윈도우가 설치된 제품만", "윈도우를 따로 사서 설치할게요", "맥북도 괜찮아요");
        assertThat(page.priorityOptions()).hasSize(3);
        assertThat(page.mustOptions()).extracting(RecommendationFormPageModel.Option::value)
                .containsExactly("weight", "ram", "ramUpgrade", "storage", "screen");
        assertThat(page.budgetPresets()).isNotEmpty();
        assertThat(page.weightPresets()).isNotEmpty();
    }

    @Test
    void resultPageMapsPickAndBuildsAdjustments() {
        LaptopOffer offer = new LaptopOffer(1L, "추천 노트북", "FAM", 800_000,
                Instant.parse("2026-12-25T00:00:00Z"), "https://link.coupang.com/a/example",
                "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3", true,
                OfferStatus.AVAILABLE, "인텔", "Core Ultra 5 125H", "Intel Graphics", 0,
                "Windows 11 Home", 14, 300, 16, true, 512, 1, 1.2, 60.0, "sRGB 90%");
        Pick pick = new Pick(offer, 800_000L, false, Fit.SUFFICIENT,
                Map.of(Purpose.DOCUMENT, Fit.SUFFICIENT),
                List.of(new Note("PRIMARY_FIT_OK", "문서 작업에 충분해요."),
                        new Note("OS_INCLUDED", "윈도우가 포함되어 있어 바로 사용할 수 있어요."),
                        new Note("RAM_OK", "RAM이 16GB라 여러 프로그램을 함께 켜기에 무난해요."),
                        new Note("MOBILITY_OK", "무게가 1.2kg이라 가끔 들고 다니기 부담이 적어요."),
                        new Note("BATTERY_OK", "배터리가 오래가요.")),
                List.of(), List.of(), List.of());
        when(advice.recommend(any(BuyerNeeds.class))).thenReturn(new Recommendation(
                Optional.of(pick), Optional.empty(), Map.of(), List.of(), Optional.empty()));
        when(advice.eligible(offer)).thenReturn(true);
        when(engine.assess(offer)).thenReturn(new Assessment(Map.of(Purpose.DOCUMENT, Fit.SUFFICIENT),
                4, 0, List.of()));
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
        assertThat(page.a().resolutionLabel()).isEqualTo("FHD");
        assertThat(page.selectedPurposes()).containsExactly("DOCUMENT");
        assertThat(page.a().fits()).filteredOn(fit -> fit.purpose().equals("DOCUMENT"))
                .singleElement()
                .satisfies(fit -> {
                    assertThat(fit.choiceLabel()).isEqualTo("문서·강의");
                    assertThat(fit.fitLabel()).isEqualTo("충분");
                });
        assertThat(page.a().reasons()).extracting(NoteView::code)
                .containsExactly("RAM_OK", "MOBILITY_OK");
        assertThat(page.b()).isNull();
        assertThat(page.noResultReasons()).isEmpty();
        assertThat(page.adjustments()).isEmpty();
        assertThat(page.conditionSummary()).anyMatch(line -> line.contains("예산 1,000,000원"));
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
                "Windows 11 Home", 14, 300, 16, true, 512, 1, 1.2, 60.0, "sRGB 100%");
        LaptopOffer cheaper = new LaptopOffer(2L, "HP 14-EP0312STU", "FAM2", 877_280,
                Instant.parse("2026-12-25T00:00:00Z"), "https://link.coupang.com/a/cheap",
                "https://www.coupang.com/vp/products/2?itemId=2&vendorItemId=3", true,
                OfferStatus.AVAILABLE, "인텔", "i5-1334U", "Intel Graphics", 0,
                "Windows 11 Home", 14, 300, 16, true, 256, 1, 1.4, 41.0, "sRGB 62.5%");
        Pick pick = new Pick(offer, 1_200_000L, false, Fit.SUFFICIENT,
                Map.of(Purpose.DOCUMENT, Fit.SUFFICIENT), List.of(), List.of(), List.of(), List.of());
        going9.laptopgg.recommendation.Relaxation tradeoff =
                new going9.laptopgg.recommendation.Relaxation(
                        going9.laptopgg.recommendation.Relaxation.Kind.SECONDARY_PURPOSE,
                        "VIDEO_EDIT", 2L, 877_280L);
        when(advice.engineOffers()).thenReturn(List.of(offer, cheaper));
        when(advice.recommend(any(BuyerNeeds.class), any())).thenReturn(new Recommendation(
                Optional.of(pick), Optional.empty(), Map.of(), List.of(), Optional.of(tradeoff)));
        when(advice.eligible(offer)).thenReturn(true);
        when(engine.assess(offer)).thenReturn(new Assessment(Map.of(Purpose.DOCUMENT, Fit.SUFFICIENT),
                4, 0, List.of()));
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
        when(advice.recommend(any(BuyerNeeds.class))).thenReturn(new Recommendation(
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
        assertThat(suggestion.kind()).isEqualTo("SECONDARY_PURPOSE");
        assertThat(suggestion.label()).isEqualTo("부가 용도 고사양 게임 빼기");
        assertThat(suggestion.resultUrl())
                .contains("also=PHOTO_DESIGN")
                .doesNotContain("also=HEAVY_GAME");
    }

    @Test
    void selfInstallAndRaiseBudgetRelaxationAppliesBothConditionsAndUsesActualAmountWithContext() {
        Relaxation relaxation = new Relaxation(
                Relaxation.Kind.ALLOW_SELF_INSTALL_AND_RAISE_BUDGET, "1599000", 8367L, 1_599_000L);
        when(advice.recommend(any(BuyerNeeds.class))).thenReturn(new Recommendation(
                Optional.empty(), Optional.empty(), Map.of(), List.of(relaxation), Optional.empty()));
        NeedsForm form = new NeedsForm();
        form.setBudget("150");
        form.setPurpose("VIDEO_EDIT");
        form.setCarry("HOME");
        form.setOs(List.of("WINDOWS_PREINSTALLED"));

        RecommendationResultPageModel page = factory.resultPage(form);

        assertThat(page.errors()).isEmpty();
        RelaxationSuggestionView suggestion = page.relaxations().get(0);
        assertThat(suggestion.kind()).isEqualTo("ALLOW_SELF_INSTALL_AND_RAISE_BUDGET");
        assertThat(suggestion.label())
                .isEqualTo("윈도우를 직접 설치하면 1,599,000원부터 있어요. 윈도우 구입비는 별도예요.");
        assertThat(suggestion.resultUrl())
                .contains("budget=1599000", "os=WINDOWS_PREINSTALLED", "os=WINDOWS_SELF_INSTALL");

        form.setLicense("true");
        page = factory.resultPage(form);
        assertThat(page.relaxations().get(0).label())
                .isEqualTo("윈도우를 직접 설치하면 1,599,000원부터 있어요.");

        form.setLicense("false");
        when(advice.policy()).thenReturn(new EnginePolicy(Duration.ofHours(48), 100_000, 100_000));
        page = factory.resultPage(form);
        assertThat(page.relaxations().get(0).label())
                .isEqualTo("윈도우를 직접 설치하면 윈도우 구입비를 더해 1,599,000원부터 있어요.");
    }

    @Test
    void resultHidesPhotoColorCautionUnlessPhotoOrVideoPurposeIsSelected() {
        LaptopOffer offer = new LaptopOffer(1L, "추천 노트북", "FAM", 800_000,
                Instant.parse("2026-12-25T00:00:00Z"), "https://link.coupang.com/a/example",
                "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3", true,
                OfferStatus.AVAILABLE, "인텔", "Core Ultra 5 125H", "Intel Graphics", 0,
                "Windows 11 Home", 14, 300, 16, true, 512, 1, 1.2, 60.0, "sRGB 62.5%");
        Pick pick = new Pick(offer, 800_000L, false, Fit.SUFFICIENT,
                Map.of(Purpose.DOCUMENT, Fit.SUFFICIENT), List.of(),
                List.of(new Note("SRGB_LOW", "색 표현 범위가 좁아 사진 작업에는 맞지 않아요."),
                        new Note("RAM_LOW", "RAM이 8GB라 부족할 수 있어요.")),
                List.of(), List.of());
        when(advice.recommend(any(BuyerNeeds.class))).thenReturn(new Recommendation(
                Optional.of(pick), Optional.empty(), Map.of(), List.of(), Optional.empty()));
        when(advice.eligible(offer)).thenReturn(true);
        when(engine.assess(offer)).thenReturn(new Assessment(Map.of(Purpose.DOCUMENT, Fit.SUFFICIENT),
                4, 0, List.of()));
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

    @Test
    void resultShowsWindowsCostCautionOnlyWithoutWindowsLicense() {
        LaptopOffer offer = new LaptopOffer(1L, "프리도스 추천 노트북", "FAM", 700_000,
                Instant.parse("2026-12-25T00:00:00Z"), "https://link.coupang.com/a/example",
                "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3", true,
                OfferStatus.AVAILABLE, "인텔", "338H", "Arc B370", 0,
                "freedos", 15, 300, 16, true, 512, 1, 1.7, 60.0, "sRGB 100%");
        Pick pick = new Pick(offer, 700_000L, false, Fit.SUFFICIENT,
                Map.of(Purpose.DOCUMENT, Fit.SUFFICIENT), List.of(),
                List.of(new Note("WINDOWS_PURCHASE_REQUIRED",
                        "윈도우가 포함되지 않아 별도로 구매해 설치해야 해요.")),
                List.of(), List.of());
        when(advice.recommend(any(BuyerNeeds.class))).thenReturn(new Recommendation(
                Optional.of(pick), Optional.empty(), Map.of(), List.of(), Optional.empty()));
        when(advice.eligible(offer)).thenReturn(true);
        when(engine.assess(offer)).thenReturn(new Assessment(Map.of(Purpose.DOCUMENT, Fit.SUFFICIENT),
                4, 0, List.of()));
        when(catalog.cardsByIds(List.of(1L))).thenReturn(Map.of(1L, new PublicCatalogCard(
                1L, "프리도스 추천 노트북", "/a.svg", 700_000, "338H", 16, 512,
                Instant.parse("2026-12-25T00:00:00Z"), "1920x1200")));
        NeedsForm form = new NeedsForm();
        form.setBudget("900000");
        form.setPurpose("DOCUMENT");
        form.setCarry("HOME");
        form.setOs(List.of("WINDOWS_SELF_INSTALL"));
        form.setLicense("false");

        RecommendationResultPageModel noLicense = factory.resultPage(form);
        assertThat(noLicense.a().cautions()).extracting(NoteView::text)
                .containsExactly("윈도우 값은 따로 들어요.");

        form.setLicense("true");
        RecommendationResultPageModel licensed = factory.resultPage(form);
        assertThat(licensed.a().cautions()).isEmpty();
    }
}
