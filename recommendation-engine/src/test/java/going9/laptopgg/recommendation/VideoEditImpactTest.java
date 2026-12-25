package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class VideoEditImpactTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    @Test
    void videoEditAsSecondaryRanksGpuTierTwoAndWaivingItExplainsTheCheaperOption() {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(Purpose.VIDEO_EDIT),
                Carry.HOME, Set.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        LaptopOffer videoPossible = TestSupport.offer(1).price(1_000_000).cpu("125U").gpu("RTX3050")
                .ram(16).storage(512).weight(1.5).os("Windows 11 Home").build();
        LaptopOffer videoInsufficient = TestSupport.offer(2).price(800_000).cpu("125U")
                .gpu("Radeon 680M").ram(16).storage(512).weight(1.5).os("Windows 11 Home").build();

        assertThat(engine.assess(videoPossible).fits().get(Purpose.VIDEO_EDIT)).isEqualTo(Fit.POSSIBLE);
        assertThat(engine.assess(videoInsufficient).fits().get(Purpose.VIDEO_EDIT))
                .isEqualTo(Fit.INSUFFICIENT);

        Recommendation recommendation = engine.recommend(
                needs, List.of(videoPossible, videoInsufficient), TestSupport.NOW);
        Pick economical = recommendation.economical().orElseThrow();
        assertThat(economical.offer().id()).isEqualTo(1L);
        assertThat(economical.reasons()).extracting(Note::text)
                .anyMatch(text -> text.contains("영상 편집도 함께"));
        assertThat(economical.cautions()).extracting(Note::code)
                .doesNotContain("SECONDARY_FIT_INSUFFICIENT");

        Relaxation tradeoff = recommendation.cheaperTradeoff().orElseThrow();
        assertThat(tradeoff.kind()).isEqualTo(Relaxation.Kind.SECONDARY_PURPOSE);
        assertThat(tradeoff.value()).isEqualTo("VIDEO_EDIT");
        assertThat(tradeoff.exampleLaptopId()).isEqualTo(2L);
        assertThat(tradeoff.exampleTotalCostWon()).isEqualTo(800_000L);
    }

    @Test
    void gpuTierOneVideoEditSecondaryProducesInsufficientCautionNotPossibleReason() {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(Purpose.VIDEO_EDIT),
                Carry.HOME, Set.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        LaptopOffer offer = TestSupport.offer(1).price(900_000).cpu("125U").gpu("Radeon 840M")
                .ram(16).storage(512).weight(1.5).os("Windows 11 Home").build();

        Pick pick = engine.recommend(needs, List.of(offer), TestSupport.NOW)
                .economical().orElseThrow();
        assertThat(pick.primaryFit()).isEqualTo(Fit.SUFFICIENT);
        assertThat(pick.reasons()).extracting(Note::code).doesNotContain("SECONDARY_FIT_OK");
        assertThat(pick.cautions()).extracting(Note::code).contains("SECONDARY_FIT_INSUFFICIENT");
        assertThat(pick.cautions()).extracting(Note::text)
                .contains("영상 편집도 함께 하기에는 성능이 부족해요.");
    }
}
