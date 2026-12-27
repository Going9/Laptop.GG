package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class SelfInstallRelaxationTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    private static BuyerNeeds preinstalledOnly(int budget) {
        return new BuyerNeeds(budget, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                Set.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
    }

    private static LaptopOffer offer(long id, int price, String os) {
        return TestSupport.offer(id).price(price).cpu("120U").ram(16).storage(512)
                .weight(1.5).screen(14).os(os).build();
    }

    @Test
    void combinesSelfInstallAndBudgetRightAfterRaiseBudgetAndKeepsItWithinThreeSuggestions() {
        LaptopOffer windows = offer(1, 1_100_000, "Windows 11 Home");
        LaptopOffer freedos = offer(2, 1_050_000, "freedos");
        LaptopOffer mac = TestSupport.offer(3).price(900_000).cpuManufacturer("애플(ARM)")
                .cpu("M5").gpu("10코어").ram(16).storage(512).weight(1.5).screen(14)
                .os("macOS Tahoe").build();
        Recommendation recommendation = engine.recommend(
                preinstalledOnly(1_000_000), List.of(windows, freedos, mac), TestSupport.NOW);

        assertThat(recommendation.best()).isEmpty();
        assertThat(recommendation.relaxations()).extracting(Relaxation::kind).containsExactly(
                Relaxation.Kind.RAISE_BUDGET,
                Relaxation.Kind.ALLOW_SELF_INSTALL_AND_RAISE_BUDGET,
                Relaxation.Kind.ALLOW_MACOS);
        Relaxation raise = recommendation.relaxations().get(0);
        assertThat(raise.value()).isEqualTo("1100000");
        assertThat(raise.exampleLaptopId()).isEqualTo(1L);
        assertThat(raise.exampleTotalCostWon()).isEqualTo(1_100_000L);

        Relaxation combined = recommendation.relaxations().get(1);
        assertThat(combined.value()).isEqualTo("1050000");
        assertThat(combined.exampleLaptopId()).isEqualTo(2L);
        assertThat(combined.exampleTotalCostWon()).isEqualTo(1_050_000L);
    }

    @Test
    void omittedWhenSelfInstallAloneAlreadyHasCandidateAtSameBudget() {
        LaptopOffer windows = offer(1, 1_500_000, "Windows 11 Home");
        LaptopOffer freedos = offer(2, 1_050_000, "freedos");
        Recommendation recommendation = engine.recommend(
                preinstalledOnly(1_200_000), List.of(windows, freedos), TestSupport.NOW);

        assertThat(recommendation.relaxations()).extracting(Relaxation::kind)
                .contains(Relaxation.Kind.RAISE_BUDGET, Relaxation.Kind.ALLOW_SELF_INSTALL)
                .doesNotContain(Relaxation.Kind.ALLOW_SELF_INSTALL_AND_RAISE_BUDGET);
    }

    @Test
    void omittedWhenCheapestOverBudgetItemIsWindowsPreinstalled() {
        LaptopOffer windows = offer(1, 1_100_000, "Windows 11 Home");
        LaptopOffer freedos = offer(2, 1_200_000, "freedos");
        Recommendation recommendation = engine.recommend(
                preinstalledOnly(1_000_000), List.of(windows, freedos), TestSupport.NOW);

        assertThat(recommendation.relaxations()).extracting(Relaxation::kind)
                .contains(Relaxation.Kind.RAISE_BUDGET)
                .doesNotContain(Relaxation.Kind.ALLOW_SELF_INSTALL_AND_RAISE_BUDGET);
    }

    @Test
    void omittedWhenRaiseBudgetSuggestionWouldBeTheSamePrice() {
        LaptopOffer freedos = offer(1, 1_050_000, "freedos");
        LaptopOffer windows = offer(2, 1_050_000, "Windows 11 Home");
        Recommendation recommendation = engine.recommend(
                preinstalledOnly(1_000_000), List.of(freedos, windows), TestSupport.NOW);

        assertThat(recommendation.relaxations()).extracting(Relaxation::kind)
                .contains(Relaxation.Kind.RAISE_BUDGET)
                .doesNotContain(Relaxation.Kind.ALLOW_SELF_INSTALL_AND_RAISE_BUDGET);
    }

    @Test
    void omittedWhenSelfInstallAlreadyAllowed() {
        BuyerNeeds alreadySelf = new BuyerNeeds(1_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                Set.of(OsChoice.WINDOWS_SELF_INSTALL), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        Recommendation recommendation = engine.recommend(
                alreadySelf, List.of(offer(1, 1_200_000, "freedos")), TestSupport.NOW);

        assertThat(recommendation.relaxations()).extracting(Relaxation::kind)
                .contains(Relaxation.Kind.RAISE_BUDGET)
                .doesNotContain(Relaxation.Kind.ALLOW_SELF_INSTALL_AND_RAISE_BUDGET);
    }

    @Test
    void combinedBudgetAndExampleCostIncludeConfiguredWindowsLicenseCost() {
        RecommendationEngine withLicense = new RecommendationEngine(
                new EnginePolicy(Duration.ofHours(48), 100_000));
        LaptopOffer freedos = offer(1, 950_000, "freedos");
        LaptopOffer windows = offer(2, 1_200_000, "Windows 11 Home");
        Recommendation recommendation = withLicense.recommend(
                preinstalledOnly(1_000_000), List.of(freedos, windows), TestSupport.NOW);

        Relaxation combined = recommendation.relaxations().stream()
                .filter(item -> item.kind() == Relaxation.Kind.ALLOW_SELF_INSTALL_AND_RAISE_BUDGET)
                .findFirst().orElseThrow();
        assertThat(combined.value()).isEqualTo("1050000");
        assertThat(combined.exampleLaptopId()).isEqualTo(1L);
        assertThat(combined.exampleTotalCostWon()).isEqualTo(1_050_000L);
    }

    @Test
    void macOnlyBuyerNeverGetsWindowsSelfInstallSuggestion() {
        BuyerNeeds macOnly = new BuyerNeeds(1_800_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                Set.of(OsChoice.MACOS), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        LaptopOffer freedos = offer(1, 1_500_000, "freedos");
        LaptopOffer windows = offer(2, 1_600_000, "Windows 11 Home");

        Recommendation recommendation = engine.recommend(
                macOnly, List.of(freedos, windows), TestSupport.NOW);

        assertThat(recommendation.best()).isEmpty();
        assertThat(recommendation.relaxations()).extracting(Relaxation::kind)
                .doesNotContain(Relaxation.Kind.ALLOW_SELF_INSTALL,
                        Relaxation.Kind.ALLOW_SELF_INSTALL_AND_RAISE_BUDGET);
    }
}
