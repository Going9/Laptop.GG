package going9.laptopgg.web.view;

import going9.laptopgg.advice.AdviceService;
import going9.laptopgg.advice.NeedsQueryService;
import going9.laptopgg.advice.RecommendationNeeds;
import going9.laptopgg.advice.TemplateNeedsAdapter;
import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.ai.NeedsTemplateMerger;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.recommendation.BuyerNeeds;
import going9.laptopgg.recommendation.Condition;
import going9.laptopgg.recommendation.Fit;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.Note;
import going9.laptopgg.recommendation.OfferStatus;
import going9.laptopgg.recommendation.Pick;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.recommendation.Recommendation;
import going9.laptopgg.recommendation.Relaxation;
import org.junit.jupiter.api.Test;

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
    private final NeedsTemplateCatalog templateCatalog = new NeedsTemplateCatalog();
    private final NeedsQueryService queryService = new NeedsQueryService(templateCatalog);
    private final TemplateNeedsAdapter adapter = new TemplateNeedsAdapter(templateCatalog);
    private final RecommendationPageModelFactory factory = new RecommendationPageModelFactory(
            advice, catalog, templateCatalog, queryService, adapter);

    @Test
    void formPageUsesCatalogLabelsOptionsAndCategoryTemplates() {
        RecommendationNeeds needs = new RecommendationNeeds(
                "COMMUTER", List.of(), 1_500_000,
                List.of(new NeedsTemplateMerger.Change("weight", "MUST", 1.3)));
        RecommendationFormPageModel page = factory.formPage(needs);

        assertThat(page.categories()).hasSize(11);
        assertThat(page.categories()).extracting(RecommendationFormPageModel.Option::label)
                .contains("대학생 과제", "이동 많은 직장인", "맥북");
        assertThat(page.carryField().options()).extracting(RecommendationFormPageModel.Option::label)
                .containsExactly("매일", "가끔", "거의 집");
        assertThat(page.osField().options()).extracting(RecommendationFormPageModel.Option::label)
                .containsExactly("윈도우 포함", "윈도우 직접 설치", "맥");
        assertThat(page.groups()).extracting(RecommendationFormPageModel.FieldGroup::title)
                .containsExactly("휴대", "성능", "화면", "제조사");
        RecommendationFormPageModel.FieldView weight = page.groups().get(0).fields().stream()
                .filter(field -> field.key().equals("weight")).findFirst().orElseThrow();
        assertThat(weight.mustValue()).isEqualTo("1.3");
        assertThat(weight.wantValue()).isEmpty();
        assertThat(page.categoryTemplatesJson()).contains("\"COMMUTER\"", "\"STUDENT\"");
    }

    @Test
    void formPageAddsUrlValueWhenItIsNotOneOfConfiguredOptions() {
        RecommendationNeeds needs = new RecommendationNeeds(
                "STUDENT", List.of(), 1_500_000,
                List.of(new NeedsTemplateMerger.Change("ram", "WANT", 4L)));
        RecommendationFormPageModel page = factory.formPage(needs);
        RecommendationFormPageModel.FieldView ram = page.groups().get(1).fields().stream()
                .filter(field -> field.key().equals("ram")).findFirst().orElseThrow();
        assertThat(ram.wantValue()).isEqualTo("4");
        assertThat(ram.options()).extracting(RecommendationFormPageModel.Option::value)
                .contains("4");
        assertThat(ram.options()).filteredOn(option -> option.value().equals("4"))
                .extracting(RecommendationFormPageModel.Option::label)
                .containsExactly("4GB 이상");
    }

    @Test
    void resultPageMapsPickConditionChipsAndNewDetailUrl() {
        LaptopOffer offer = offer(1L, "추천 노트북", 800_000);
        Pick pick = new Pick(offer, 800_000L, false, Fit.SUFFICIENT,
                Map.of(Purpose.DOCUMENT, Fit.SUFFICIENT),
                List.of(new Note("PRIMARY_FIT_OK", "문서 작업에 충분해요."),
                        new Note("RAM_OK", "RAM이 16GB라 여러 프로그램을 함께 켜기에 무난해요.")),
                List.of(), List.of(), List.of(), 80.0);
        when(advice.engineOffers()).thenReturn(List.of(offer));
        when(advice.recommend(any(BuyerNeeds.class), any())).thenReturn(new Recommendation(
                Optional.of(pick), Optional.empty(), Map.of(), List.of(), Optional.empty()));
        when(advice.eligible(offer)).thenReturn(true);
        when(catalog.cardsByIds(List.of(1L))).thenReturn(Map.of(1L, new PublicCatalogCard(
                1L, "추천 노트북", "/a.svg", 800_000, "Core Ultra 5 125H", 16, 512,
                Instant.parse("2026-12-25T00:00:00Z"), "1920x1200")));
        RecommendationNeeds needs = new RecommendationNeeds(
                "OFFICE", List.of(), 1_000_000,
                List.of(new NeedsTemplateMerger.Change("weight", "WANT", 1.4)));

        RecommendationResultPageModel page = factory.resultPage(needs, List.of(), List.of());

        assertThat(page.errors()).isEmpty();
        assertThat(page.a()).isNotNull();
        assertThat(page.a().name()).isEqualTo("추천 노트북");
        assertThat(page.a().detailUrl())
                .startsWith("/laptops/1?category=OFFICE")
                .contains("budget=1000000", "set=weight:WANT:1.4")
                .doesNotContain("purpose=", "maxWeight=");
        assertThat(page.topConditions()).extracting(ConditionChipView::label)
                .contains("직장인 사무", "100만원 이하", "1.4kg 이하 되도록");
        assertThat(page.baseConditions()).extracting(ConditionChipView::label)
                .contains("RAM 16GB 이상 되도록", "CPU 문서용 이상 꼭");
        assertThat(page.editUrl()).startsWith("/recommends?category=OFFICE").contains("set=weight:WANT:1.4");
        assertThat(page.a().reasons()).extracting(NoteView::code).containsExactly("RAM_OK");
    }

    @Test
    void relaxationResultUrlsUseNewConditionAddresses() {
        RecommendationNeeds needs = new RecommendationNeeds("STUDENT", List.of(), 1_500_000, List.of());
        Relaxation condition = new Relaxation(
                Relaxation.Kind.CONDITION, "32", 1L, 900_000L, Condition.RAM);
        assertThat(factory.relaxationResultUrl(needs, condition))
                .startsWith("/recommends/result?")
                .contains("category=STUDENT", "budget=1500000", "set=ram:MUST:32")
                .doesNotContain("purpose=", "minRam=");

        Relaxation preferred = new Relaxation(
                Relaxation.Kind.PREFERRED_CONDITION, "weight", 1L, 900_000L);
        assertThat(factory.relaxationResultUrl(needs, preferred))
                .startsWith("/recommends/result?")
                .contains("category=STUDENT", "budget=1500000", "set=weight:OFF")
                .doesNotContain("maxWeight=");
    }

    @Test
    void removingUserConditionRevertsToCategoryDefaultAndCombinesScreenRange() {
        when(advice.engineOffers()).thenReturn(List.of());
        when(advice.recommend(any(BuyerNeeds.class), any())).thenReturn(new Recommendation(
                Optional.empty(), Optional.empty(), Map.of(), List.of(), Optional.empty()));
        RecommendationNeeds needs = new RecommendationNeeds(
                "COMMUTER", List.of(), 1_500_000,
                List.of(
                        new NeedsTemplateMerger.Change("ram", "WANT", 32L),
                        new NeedsTemplateMerger.Change("screenMin", "MUST", 14L),
                        new NeedsTemplateMerger.Change("screenMax", "MUST", 16L)));

        RecommendationResultPageModel page = factory.resultPage(needs, List.of(), List.of());

        assertThat(page.topConditions()).extracting(ConditionChipView::label)
                .contains("RAM 32GB 이상 되도록", "화면 14~16형 꼭")
                .doesNotContain("화면 14형 이상 꼭", "화면 16형 이하 꼭");
        ConditionChipView ram = page.topConditions().stream()
                .filter(chip -> chip.label().equals("RAM 32GB 이상 되도록")).findFirst().orElseThrow();
        assertThat(ram.removeUrl()).doesNotContain("ram", "OFF");
        ConditionChipView screen = page.topConditions().stream()
                .filter(chip -> chip.label().equals("화면 14~16형 꼭")).findFirst().orElseThrow();
        assertThat(screen.removeUrl())
                .doesNotContain("screenMin", "screenMax", "OFF")
                .contains("set=ram:WANT:32");

        RecommendationNeeds sameSize = new RecommendationNeeds(
                "COMMUTER", List.of(), 1_500_000,
                List.of(
                        new NeedsTemplateMerger.Change("screenMin", "MUST", 14L),
                        new NeedsTemplateMerger.Change("screenMax", "MUST", 14L)));
        RecommendationResultPageModel samePage = factory.resultPage(sameSize, List.of(), List.of());
        assertThat(samePage.topConditions()).extracting(ConditionChipView::label)
                .contains("화면 14형 꼭");
    }

    @Test
    void numberedCategoryEchoShowsAsTopConditionButUnnumberedEchoStaysBase() {
        when(advice.engineOffers()).thenReturn(List.of());
        when(advice.recommend(any(BuyerNeeds.class), any())).thenReturn(new Recommendation(
                Optional.empty(), Optional.empty(), Map.of(), List.of(), Optional.empty()));
        RecommendationNeeds numbered = new RecommendationNeeds(
                "STUDENT", List.of(), 1_200_000,
                List.of(new NeedsTemplateMerger.Change("ram", "MUST", 16L)));
        RecommendationResultPageModel numberedPage = factory.resultPage(numbered, List.of(), List.of());
        assertThat(numberedPage.topConditions()).extracting(ConditionChipView::label)
                .contains("RAM 16GB 이상 꼭");
        assertThat(numberedPage.editUrl()).contains("set=ram:MUST:16");

        RecommendationNeeds unnumbered = new RecommendationNeeds("STUDENT", List.of(), 1_200_000, List.of());
        RecommendationResultPageModel plainPage = factory.resultPage(unnumbered, List.of(), List.of());
        assertThat(plainPage.topConditions()).extracting(ConditionChipView::label)
                .doesNotContain("RAM 16GB 이상 꼭");
        assertThat(plainPage.baseConditions()).extracting(ConditionChipView::label)
                .contains("RAM 16GB 이상 되도록");
    }

    @Test
    void guessConditionStaysInBaseConditionsAndUrlUsesGuess() {
        when(advice.engineOffers()).thenReturn(List.of());
        when(advice.recommend(any(BuyerNeeds.class), any())).thenReturn(new Recommendation(
                Optional.empty(), Optional.empty(), Map.of(), List.of(), Optional.empty()));
        RecommendationNeeds needs = new RecommendationNeeds(
                "STUDENT", List.of(), 1_500_000,
                List.of(new NeedsTemplateMerger.Change("battery", "GUESS", 75L)));

        RecommendationResultPageModel page = factory.resultPage(needs, List.of(), List.of());

        assertThat(page.topConditions()).extracting(ConditionChipView::field)
                .doesNotContain("battery");
        assertThat(page.baseConditions()).filteredOn(chip -> "battery".equals(chip.field()))
                .singleElement()
                .satisfies(chip -> {
                    assertThat(chip.label()).isEqualTo("배터리 75Wh 이상 되도록");
                    assertThat(chip.base()).isTrue();
                    assertThat(chip.removeUrl()).isNull();
                });
        assertThat(page.editUrl()).contains("set=battery:GUESS:75");
    }

    @Test
    void resultPageShowsValidationErrorsWithoutCallingEngine() {
        RecommendationResultPageModel page = factory.resultPage(
                new RecommendationNeeds("NOPE", List.of(), null, List.of()),
                List.of("쓰는 일을 확인해 주세요: NOPE", "예산을 입력해 주세요."),
                List.of());

        assertThat(page.a()).isNull();
        assertThat(page.errors()).contains("쓰는 일을 확인해 주세요: NOPE", "예산을 입력해 주세요.");
    }

    private static LaptopOffer offer(long id, String name, int price) {
        return new LaptopOffer(id, name, "FAM", price,
                Instant.parse("2026-12-25T00:00:00Z"), "https://link.coupang.com/a/example",
                "https://www.coupang.com/vp/products/1?itemId=2&vendorItemId=3", true,
                OfferStatus.AVAILABLE, "인텔", "Core Ultra 5 125H", "Intel Graphics", 0,
                "Windows 11 Home", 14, 300, 16, true, 512, 1, 1.2, 60.0, "sRGB 90%", null, null, null);
    }
}
