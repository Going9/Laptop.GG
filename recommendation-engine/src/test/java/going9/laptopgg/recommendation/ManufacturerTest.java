package going9.laptopgg.recommendation;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ManufacturerTest {
    @Test
    void definesValuesDisplayNamesAndAsGradesInOnePlace() {
        assertThat(Arrays.stream(Manufacturer.values()).collect(java.util.stream.Collectors.toMap(
                Manufacturer::name, manufacturer -> manufacturer.displayName() + ":" + manufacturer.asGrade())))
                .containsExactlyInAnyOrderEntriesOf(Map.ofEntries(
                        Map.entry("SAMSUNG", "삼성전자:1"),
                        Map.entry("LG", "LG전자:1"),
                        Map.entry("HP", "HP:2"),
                        Map.entry("DELL", "델:2"),
                        Map.entry("APPLE", "애플:2"),
                        Map.entry("MICROSOFT", "마이크로소프트:2"),
                        Map.entry("RAZER", "레이저:3"),
                        Map.entry("MSI", "MSI:3"),
                        Map.entry("ASUS", "에이수스:3"),
                        Map.entry("LENOVO", "레노버:3"),
                        Map.entry("ACER", "에이서:3"),
                        Map.entry("GIGABYTE", "기가바이트:3")));
    }

    @Test
    void findsManufacturerFromFirstProductNameWordWithAllSupportedSpellings() {
        Map<String, Manufacturer> cases = Map.ofEntries(
                Map.entry("삼성 갤럭시북", Manufacturer.SAMSUNG),
                Map.entry("삼성전자 갤럭시북", Manufacturer.SAMSUNG),
                Map.entry("Samsung Galaxy Book", Manufacturer.SAMSUNG),
                Map.entry("samsung book", Manufacturer.SAMSUNG),
                Map.entry("LG 그램", Manufacturer.LG),
                Map.entry("LG전자 그램", Manufacturer.LG),
                Map.entry("lg gram", Manufacturer.LG),
                Map.entry("HP 오멘", Manufacturer.HP),
                Map.entry("hp 노트북", Manufacturer.HP),
                Map.entry("델 노트북", Manufacturer.DELL),
                Map.entry("DELL XPS", Manufacturer.DELL),
                Map.entry("Dell Inspiron", Manufacturer.DELL),
                Map.entry("애플 맥북", Manufacturer.APPLE),
                Map.entry("Apple MacBook", Manufacturer.APPLE),
                Map.entry("APPLE 맥북", Manufacturer.APPLE),
                Map.entry("마이크로소프트 서피스", Manufacturer.MICROSOFT),
                Map.entry("Microsoft Surface", Manufacturer.MICROSOFT),
                Map.entry("레이저 블레이드", Manufacturer.RAZER),
                Map.entry("Razer Blade", Manufacturer.RAZER),
                Map.entry("MSI 모던", Manufacturer.MSI),
                Map.entry("msi 프레스티지", Manufacturer.MSI),
                Map.entry("에이수스 젠북", Manufacturer.ASUS),
                Map.entry("ASUS ROG", Manufacturer.ASUS),
                Map.entry("asus zenbook", Manufacturer.ASUS),
                Map.entry("레노버 씽크패드", Manufacturer.LENOVO),
                Map.entry("Lenovo ThinkPad", Manufacturer.LENOVO),
                Map.entry("lenovo idea", Manufacturer.LENOVO),
                Map.entry("에이서 스위프트", Manufacturer.ACER),
                Map.entry("Acer Swift", Manufacturer.ACER),
                Map.entry("acer aspire", Manufacturer.ACER),
                Map.entry("기가바이트 오라우드", Manufacturer.GIGABYTE),
                Map.entry("Gigabyte Aero", Manufacturer.GIGABYTE),
                Map.entry("gigabyte gaming", Manufacturer.GIGABYTE),
                Map.entry("  \tSamsung Galaxy Book", Manufacturer.SAMSUNG),
                Map.entry("SAMSUNG", Manufacturer.SAMSUNG));
        for (Map.Entry<String, Manufacturer> entry : cases.entrySet()) {
            assertThat(Manufacturer.fromProductName(entry.getKey()))
                    .as(entry.getKey()).contains(entry.getValue());
            assertThat(Manufacturer.fromText(entry.getValue().displayName()))
                    .as(entry.getValue().displayName()).contains(entry.getValue());
            assertThat(Manufacturer.fromText(entry.getValue().name().toLowerCase()))
                    .as(entry.getValue().name()).contains(entry.getValue());
        }
        assertThat(Manufacturer.fromProductName("노트북 삼성")).isEmpty();
        assertThat(Manufacturer.fromProductName("Sony 노트북")).isEmpty();
        assertThat(Manufacturer.fromProductName("2025 Samsung 노트북")).isEmpty();
        assertThat(Manufacturer.fromProductName("   ")).isEmpty();
        assertThat(Manufacturer.fromProductName(null)).isEmpty();
        assertThat(Manufacturer.fromText("Unknown")).isEmpty();
    }

    @Test
    void manufacturerValueDoesNotChangeRecommendationResults() {
        RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());
        List<BuyerNeeds> scenarios = List.of(
                TestSupport.needs(1_500_000, Purpose.DOCUMENT, Carry.DAILY),
                TestSupport.needs(2_000_000, Purpose.VIDEO_EDIT, Carry.SOMETIMES),
                TestSupport.needs(3_000_000, Purpose.HEAVY_GAME, Carry.SOMETIMES),
                TestSupport.needs(1_200_000, Purpose.LIGHT_GAME, Carry.HOME));
        List<LaptopOffer> original = TestSupport.catalog();
        List<LaptopOffer> stripped = original.stream().map(offer -> copy(offer, null)).toList();
        List<LaptopOffer> reassigned = original.stream().map(offer -> copy(offer,
                Manufacturer.values()[(int) Math.floorMod(offer.id(), Manufacturer.values().length)])).toList();
        for (BuyerNeeds needs : scenarios) {
            Recommendation expected = mustFind(engine.recommend(needs, original, TestSupport.NOW));
            assertThat(withoutManufacturer(engine.recommend(needs, stripped, TestSupport.NOW)))
                    .isEqualTo(withoutManufacturer(expected));
            assertThat(withoutManufacturer(engine.recommend(needs, reassigned, TestSupport.NOW)))
                    .isEqualTo(withoutManufacturer(expected));
        }
    }

    private static Recommendation mustFind(Recommendation recommendation) {
        assertThat(recommendation.best()).isPresent();
        return recommendation;
    }

    private static Recommendation withoutManufacturer(Recommendation recommendation) {
        return new Recommendation(
                recommendation.best().map(ManufacturerTest::withoutManufacturer),
                recommendation.alternative().map(ManufacturerTest::withoutManufacturer),
                recommendation.excluded(),
                recommendation.relaxations(),
                recommendation.cheaperTradeoff(),
                recommendation.alternativeBenefit());
    }

    private static Pick withoutManufacturer(Pick pick) {
        return new Pick(copy(pick.offer(), null), pick.totalCostWon(), pick.windowsCostUnknown(),
                pick.primaryFit(), pick.fits(), pick.reasons(), pick.cautions(), pick.unknowns(),
                pick.differences(), pick.score());
    }

    private static LaptopOffer copy(LaptopOffer offer, Manufacturer manufacturer) {
        return new LaptopOffer(
                offer.id(),
                offer.name(),
                offer.modelFamily(),
                offer.priceWon(),
                offer.priceCheckedAt(),
                offer.affiliateUrl(),
                offer.sourceProductUrl(),
                offer.active(),
                offer.offerStatus(),
                offer.cpuManufacturer(),
                offer.cpu(),
                offer.gpu(),
                offer.tgpWatt(),
                offer.os(),
                offer.screenInch(),
                offer.brightnessNit(),
                offer.ramGb(),
                offer.ramUpgradeable(),
                offer.storageGb(),
                offer.storageSlots(),
                offer.weightKg(),
                offer.batteryWh(),
                offer.colorGamut(),
                offer.resolution(),
                offer.refreshRateHz(),
                manufacturer,
                offer.usbCPd());
    }
}
