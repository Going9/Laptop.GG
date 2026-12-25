package going9.laptopgg.pricing;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PriceTrendTest {
    private PriceRecord at(int price, String time) {
        return new PriceRecord(price, Instant.parse(time));
    }

    @Test
    void eachPriceHoldsUntilTheNextChangeAndTheLastOneUntilTheLastCheck() {
        PriceTrend trend = PriceTrend.of(List.of(
                at(200, "2026-12-01T00:00:00Z"),
                at(100, "2026-12-02T00:00:00Z"),
                at(150, "2026-12-04T00:00:00Z")), Instant.parse("2026-12-05T00:00:00Z"));

        assertThat(trend).isNotNull();
        assertThat(trend.getLine()).isEqualTo("M0 0.00H0.00V0.00H25.00V100.00H75.00V50.00H100");
        assertThat(trend.getEndDot()).isEqualTo("M100 50.00h0");
        assertThat(trend.getSteps().stream().map(PriceStep::change).toList())
                .containsExactly(null, -100, 50);
        assertThat(trend.getSteps().stream().map(step -> List.of(step.x(), step.width())).toList())
                .containsExactly(List.of("0.00", "25.00"), List.of("25.00", "50.00"), List.of("75.00", "25.00"));
        assertThat(List.of(trend.getCurrent().price(), trend.getLowest(), trend.getHighest()))
                .containsExactly(150, 100, 200);
    }

    @Test
    void repeatedPricesMergeAndDatesUseKoreanTime() {
        PriceTrend trend = PriceTrend.of(List.of(
                at(100, "2026-12-01T16:00:00Z"),
                at(100, "2026-12-03T00:00:00Z")), null);

        assertThat(trend).isNotNull();
        assertThat(trend.getSteps()).hasSize(1);
        assertThat(trend.getFirst().date()).isEqualTo("2026-12-02");
        assertThat(PriceTrend.of(List.of(), Instant.now())).isNull();
    }

    @Test
    void changesRecordedAtTheSameInstantStillProduceFiniteCoordinates() {
        String now = "2026-12-01T00:00:00Z";
        PriceTrend trend = PriceTrend.of(List.of(at(200, now), at(100, now)), Instant.parse(now));
        assertThat(trend).isNotNull();
        assertThat(trend.getLine()).doesNotContain("NaN", "Infinity");
    }
}
