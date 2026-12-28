package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class SelectedPurposeRuleTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    private static BuyerNeeds needs(
            int budget,
            Purpose primary,
            Set<Purpose> secondary,
            Carry carry,
            Set<OsChoice> os,
            Conditions required
    ) {
        return new BuyerNeeds(budget, primary, secondary, carry, os, false, Priority.BALANCED,
                false, required, Conditions.none());
    }

    private static void assertAllPicksFitSelectedPurposes(BuyerNeeds needs, Recommendation recommendation) {
        recommendation.best().ifPresent(pick -> assertPickFits(needs, pick));
        recommendation.alternative().ifPresent(pick -> assertPickFits(needs, pick));
    }

    private static void assertPickFits(BuyerNeeds needs, Pick pick) {
        assertThat(pick.fits().get(needs.primaryPurpose())).isIn(Fit.POSSIBLE, Fit.SUFFICIENT);
        for (Purpose purpose : needs.secondaryPurposes()) {
            assertThat(pick.fits().getOrDefault(purpose, Fit.UNKNOWN))
                    .as("selected purpose " + purpose.name())
                    .isIn(Fit.POSSIBLE, Fit.SUFFICIENT);
        }
    }

    @Test
    void codingWithPhotoDesignAndHeavyGameAtOnePointSevenMillionOrdersSuggestions() {
        BuyerNeeds needs = new BuyerNeeds(1_700_000, Purpose.CODING,
                Set.of(Purpose.PHOTO_DESIGN, Purpose.HEAVY_GAME), Carry.SOMETIMES,
                Set.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED, false,
                Conditions.none(), Conditions.none());

        Recommendation recommendation = engine.recommend(needs, TestSupport.catalog(), TestSupport.NOW);

        assertThat(recommendation.best()).isEmpty();
        assertThat(recommendation.excluded()).containsKey(Exclusion.PURPOSE_INSUFFICIENT);
        assertThat(recommendation.relaxations()).extracting(Relaxation::kind).containsExactly(
                Relaxation.Kind.ALLOW_SELF_INSTALL,
                Relaxation.Kind.SECONDARY_PURPOSE,
                Relaxation.Kind.RAISE_BUDGET);
        Relaxation selfInstall = recommendation.relaxations().get(0);
        assertThat(selfInstall.exampleLaptopId()).isEqualTo(8367L);
        assertThat(selfInstall.exampleTotalCostWon()).isEqualTo(1_599_000L);
        Relaxation dropSecondary = recommendation.relaxations().get(1);
        assertThat(dropSecondary.value()).isEqualTo("HEAVY_GAME");
        assertThat(dropSecondary.exampleLaptopId()).isEqualTo(8082L);
        assertThat(dropSecondary.exampleTotalCostWon()).isEqualTo(1_619_000L);
        Relaxation raiseBudget = recommendation.relaxations().get(2);
        assertThat(raiseBudget.exampleLaptopId()).isEqualTo(8617L);
        assertThat(raiseBudget.exampleTotalCostWon()).isEqualTo(2_849_000L);
    }

    @Test
    void codingAndHeavyGameAtTwoMillionNeverRecommendInsufficientSecondaryPurpose() {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.CODING, Set.of(Purpose.HEAVY_GAME),
                Carry.SOMETIMES, Set.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED,
                false, Conditions.none(), Conditions.none());

        Recommendation recommendation = engine.recommend(needs, TestSupport.catalog(), TestSupport.NOW);

        assertAllPicksFitSelectedPurposes(needs, recommendation);
        assertThat(recommendation.excluded()).containsKey(Exclusion.PURPOSE_INSUFFICIENT);
    }

    @Test
    void photoDesignAndVideoEditAtTwoMillionDailyCarryNeverRecommendInsufficientSecondaryPurpose() {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.PHOTO_DESIGN, Set.of(Purpose.VIDEO_EDIT),
                Carry.DAILY, Set.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED, false,
                Conditions.none(), Conditions.none());

        Recommendation recommendation = engine.recommend(needs, TestSupport.catalog(), TestSupport.NOW);

        assertAllPicksFitSelectedPurposes(needs, recommendation);
        assertThat(recommendation.excluded()).containsKey(Exclusion.PURPOSE_INSUFFICIENT);
    }

    @Test
    void documentLightGameAndVideoEditAtOnePointTwoMillionDailyCarryNeverRecommendInsufficientSecondary() {
        BuyerNeeds needs = new BuyerNeeds(1_200_000, Purpose.DOCUMENT,
                Set.of(Purpose.LIGHT_GAME, Purpose.VIDEO_EDIT), Carry.DAILY,
                Set.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED, false,
                Conditions.none(), Conditions.none());

        Recommendation recommendation = engine.recommend(needs, TestSupport.catalog(), TestSupport.NOW);

        assertAllPicksFitSelectedPurposes(needs, recommendation);
        assertThat(recommendation.excluded()).containsKey(Exclusion.PURPOSE_INSUFFICIENT);
    }

    @Test
    void secondaryPurposeSuggestionPicksTheCheapestSuccessfulRemoval() {
        BuyerNeeds needs = needs(2_000_000, Purpose.DOCUMENT,
                Set.of(Purpose.PHOTO_DESIGN, Purpose.HEAVY_GAME), Carry.HOME,
                Set.of(OsChoice.WINDOWS_PREINSTALLED), Conditions.none());
        LaptopOffer photoOnly = TestSupport.offer(1).price(1_000_000).cpu("125U")
                .gpu("Intel Graphics").ram(16).storage(512).gamut("sRGB 100%")
                .os("Windows 11 Home").build();
        LaptopOffer gameOnly = TestSupport.offer(2).price(1_100_000).cpu("N100")
                .gpu("RTX4050").tgp(90).ram(16).storage(512).gamut("sRGB 62.5%")
                .os("Windows 11 Home").build();

        Recommendation recommendation = engine.recommend(
                needs, List.of(photoOnly, gameOnly), TestSupport.NOW);

        assertThat(recommendation.best()).isEmpty();
        assertThat(recommendation.relaxations()).hasSize(1);
        Relaxation suggestion = recommendation.relaxations().get(0);
        assertThat(suggestion.kind()).isEqualTo(Relaxation.Kind.SECONDARY_PURPOSE);
        assertThat(suggestion.value()).isEqualTo("HEAVY_GAME");
        assertThat(suggestion.exampleLaptopId()).isEqualTo(1L);
        assertThat(suggestion.exampleTotalCostWon()).isEqualTo(1_000_000L);
    }

    @Test
    void noSecondaryPurposeSuggestionWhenDroppingOneStillLeavesNoResult() {
        BuyerNeeds needs = needs(1_000_000, Purpose.DOCUMENT, Set.of(Purpose.LIGHT_GAME),
                Carry.HOME, Set.of(OsChoice.WINDOWS_PREINSTALLED), Conditions.none());
        LaptopOffer overBudgetWeak = TestSupport.offer(1).price(1_500_000).cpu("N100")
                .gpu("Intel Graphics").ram(8).storage(512).os("Windows 11 Home").build();

        Recommendation recommendation = engine.recommend(
                needs, List.of(overBudgetWeak), TestSupport.NOW);

        assertThat(recommendation.best()).isEmpty();
        assertThat(recommendation.relaxations()).extracting(Relaxation::kind)
                .doesNotContain(Relaxation.Kind.SECONDARY_PURPOSE);
    }

    @Test
    void suggestionOrderKeepsThreeSuggestionsWithSelfInstallAndSecondaryPurposeFirst() {
        BuyerNeeds needs = needs(1_000_000, Purpose.DOCUMENT, Set.of(Purpose.LIGHT_GAME),
                Carry.HOME, Set.of(OsChoice.WINDOWS_PREINSTALLED),
                TestSupport.conditions(1.2, null, null, null, null, null));
        LaptopOffer freedosFit = TestSupport.offer(1).price(900_000).cpu("125U")
                .gpu("Intel Graphics").ram(16).storage(512).weight(1.0).os("freedos").build();
        LaptopOffer weakDocument = TestSupport.offer(2).price(800_000).cpu("N100")
                .gpu("Intel Graphics").ram(8).storage(512).weight(1.0)
                .os("Windows 11 Home").build();
        LaptopOffer overBudgetFit = TestSupport.offer(3).price(1_300_000).cpu("125U")
                .gpu("Intel Graphics").ram(16).storage(512).weight(1.1)
                .os("Windows 11 Home").build();
        LaptopOffer tooHeavyFit = TestSupport.offer(4).price(950_000).cpu("125U")
                .gpu("Intel Graphics").ram(16).storage(512).weight(1.6)
                .os("Windows 11 Home").build();

        Recommendation recommendation = engine.recommend(
                needs, List.of(freedosFit, weakDocument, overBudgetFit, tooHeavyFit), TestSupport.NOW);

        assertThat(recommendation.best()).isEmpty();
        assertThat(recommendation.relaxations()).extracting(Relaxation::kind).containsExactly(
                Relaxation.Kind.ALLOW_SELF_INSTALL,
                Relaxation.Kind.SECONDARY_PURPOSE,
                Relaxation.Kind.RAISE_BUDGET);
        assertThat(recommendation.relaxations()).hasSize(3);
    }

    @Test
    void raiseBudgetSuggestionIgnoresCheaperOverBudgetProductThatLacksSecondaryPurpose() {
        BuyerNeeds needs = needs(1_000_000, Purpose.DOCUMENT, Set.of(Purpose.HEAVY_GAME),
                Carry.HOME, Set.of(OsChoice.WINDOWS_PREINSTALLED), Conditions.none());
        LaptopOffer weakCheaper = TestSupport.offer(1).price(1_200_000).cpu("255H")
                .gpu("Intel Graphics").ram(16).storage(512).os("Windows 11 Home").build();
        LaptopOffer goodExpensive = TestSupport.offer(2).price(1_500_000).cpu("255H")
                .gpu("RTX5060").tgp(90).ram(16).storage(512).os("Windows 11 Home").build();

        Recommendation recommendation = engine.recommend(
                needs, List.of(weakCheaper, goodExpensive), TestSupport.NOW);

        assertThat(recommendation.best()).isEmpty();
        assertThat(recommendation.relaxations()).extracting(Relaxation::kind).containsExactly(
                Relaxation.Kind.RAISE_BUDGET);
        Relaxation raise = recommendation.relaxations().get(0);
        assertThat(raise.value()).isEqualTo("1500000");
        assertThat(raise.exampleLaptopId()).isEqualTo(2L);
        assertThat(raise.exampleTotalCostWon()).isEqualTo(1_500_000L);
    }

    @Test
    void weightRelaxationIgnoresCheaperProductThatLacksSecondaryPurpose() {
        BuyerNeeds needs = needs(2_000_000, Purpose.DOCUMENT, Set.of(Purpose.HEAVY_GAME),
                Carry.HOME, EnumSet.of(OsChoice.WINDOWS_PREINSTALLED),
                TestSupport.conditions(1.5, null, null, null, null, null));
        LaptopOffer weakLighter = TestSupport.offer(1).price(800_000).cpu("255H")
                .gpu("Intel Graphics").ram(16).storage(512).weight(1.6)
                .os("Windows 11 Home").build();
        LaptopOffer goodHeavier = TestSupport.offer(2).price(1_000_000).cpu("255H")
                .gpu("RTX5060").tgp(90).ram(16).storage(512).weight(1.8)
                .os("Windows 11 Home").build();

        Recommendation recommendation = engine.recommend(
                needs, List.of(weakLighter, goodHeavier), TestSupport.NOW);

        Relaxation weight = recommendation.relaxations().stream()
                .filter(item -> item.kind() == Relaxation.Kind.CONDITION
                        && item.condition() == Condition.WEIGHT)
                .findFirst().orElseThrow();
        assertThat(weight.value()).isEqualTo("1.8");
        assertThat(weight.exampleLaptopId()).isEqualTo(2L);
        assertThat(weight.exampleTotalCostWon()).isEqualTo(1_000_000L);
    }

    @Test
    void ramRelaxationIgnoresCheaperProductThatLacksSecondaryPurpose() {
        BuyerNeeds needs = needs(2_000_000, Purpose.DOCUMENT, Set.of(Purpose.HEAVY_GAME),
                Carry.HOME, EnumSet.of(OsChoice.WINDOWS_PREINSTALLED),
                TestSupport.conditions(null, 32, null, null, null, null));
        LaptopOffer weakMoreRam = TestSupport.offer(1).price(800_000).cpu("255H")
                .gpu("Intel Graphics").ram(24).storage(512).os("Windows 11 Home").build();
        LaptopOffer goodLessRam = TestSupport.offer(2).price(1_000_000).cpu("255H")
                .gpu("RTX5060").tgp(90).ram(16).storage(512).os("Windows 11 Home").build();

        Recommendation recommendation = engine.recommend(
                needs, List.of(weakMoreRam, goodLessRam), TestSupport.NOW);

        Relaxation ram = recommendation.relaxations().stream()
                .filter(item -> item.kind() == Relaxation.Kind.CONDITION
                        && item.condition() == Condition.RAM)
                .findFirst().orElseThrow();
        assertThat(ram.value()).isEqualTo("16");
        assertThat(ram.exampleLaptopId()).isEqualTo(2L);
        assertThat(ram.exampleTotalCostWon()).isEqualTo(1_000_000L);
    }

    @Test
    void storageRelaxationIgnoresCheaperProductThatLacksSecondaryPurpose() {
        BuyerNeeds needs = needs(2_000_000, Purpose.DOCUMENT, Set.of(Purpose.HEAVY_GAME),
                Carry.HOME, EnumSet.of(OsChoice.WINDOWS_PREINSTALLED),
                TestSupport.conditions(null, null, null, 1024, null, null));
        LaptopOffer weakMoreStorage = TestSupport.offer(1).price(800_000).cpu("255H")
                .gpu("Intel Graphics").ram(16).storage(768).os("Windows 11 Home").build();
        LaptopOffer goodLessStorage = TestSupport.offer(2).price(1_000_000).cpu("255H")
                .gpu("RTX5060").tgp(90).ram(16).storage(512).os("Windows 11 Home").build();

        Recommendation recommendation = engine.recommend(
                needs, List.of(weakMoreStorage, goodLessStorage), TestSupport.NOW);

        Relaxation storage = recommendation.relaxations().stream()
                .filter(item -> item.kind() == Relaxation.Kind.CONDITION
                        && item.condition() == Condition.STORAGE)
                .findFirst().orElseThrow();
        assertThat(storage.value()).isEqualTo("512");
        assertThat(storage.exampleLaptopId()).isEqualTo(2L);
        assertThat(storage.exampleTotalCostWon()).isEqualTo(1_000_000L);
    }

    @Test
    void screenRelaxationIgnoresCheaperProductThatLacksSecondaryPurpose() {
        BuyerNeeds needs = needs(2_000_000, Purpose.DOCUMENT, Set.of(Purpose.HEAVY_GAME),
                Carry.HOME, EnumSet.of(OsChoice.WINDOWS_PREINSTALLED),
                TestSupport.conditions(null, null, null, null, 16, null));
        LaptopOffer weakLargerScreen = TestSupport.offer(1).price(800_000).cpu("255H")
                .gpu("Intel Graphics").ram(16).storage(512).screen(15)
                .os("Windows 11 Home").build();
        LaptopOffer goodSmallerScreen = TestSupport.offer(2).price(1_000_000).cpu("255H")
                .gpu("RTX5060").tgp(90).ram(16).storage(512).screen(14)
                .os("Windows 11 Home").build();

        Recommendation recommendation = engine.recommend(
                needs, List.of(weakLargerScreen, goodSmallerScreen), TestSupport.NOW);

        Relaxation screen = recommendation.relaxations().stream()
                .filter(item -> item.kind() == Relaxation.Kind.CONDITION
                        && item.condition() == Condition.SCREEN_MIN)
                .findFirst().orElseThrow();
        assertThat(screen.value()).isEqualTo("14");
        assertThat(screen.exampleLaptopId()).isEqualTo(2L);
        assertThat(screen.exampleTotalCostWon()).isEqualTo(1_000_000L);
    }
}
