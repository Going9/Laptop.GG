package going9.laptopgg.web.view;

import going9.laptopgg.recommendation.Difference;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.OfferStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class DifferenceViewTest {
    @Test
    void cpuDifferenceTextUsesDisplayLabelsWithoutChangingOtherDifferences() {
        LaptopOffer base = offer(1L, "AMD", "340");
        LaptopOffer other = offer(2L, "인텔", "356H");
        Difference difference = new Difference("cpuTier", "3", "4", Difference.Direction.BETTER,
                "처리 속도가 한 단계 빨라요(340 → 356H).");

        DifferenceView view = DifferenceView.from(difference, base, other);

        assertThat(view.text()).isEqualTo("처리 속도가 한 단계 빨라요(AMD 340 → 인텔 356H).");
        assertThat(view.baseValue()).isEqualTo("3");
        assertThat(view.otherValue()).isEqualTo("4");
    }

    @Test
    void gpuDifferenceTextIsKeptAsIs() {
        LaptopOffer base = offer(1L, "AMD", "340");
        LaptopOffer other = offer(2L, "인텔", "356H");
        Difference difference = new Difference("gpuTier", "4", "5", Difference.Direction.BETTER,
                "그래픽 성능이 한 단계 높아요(RTX5060 → RTX5070).");

        DifferenceView view = DifferenceView.from(difference, base, other);

        assertThat(view.text()).isEqualTo("그래픽 성능이 한 단계 높아요(RTX5060 → RTX5070).");
    }

    private static LaptopOffer offer(long id, String manufacturer, String cpu) {
        return new LaptopOffer(id, "노트북 " + id, null, 1_000_000,
                Instant.parse("2026-12-25T00:00:00Z"), "https://link.coupang.com/a/test",
                "https://www.coupang.com/vp/products/1?itemId=1&vendorItemId=2", true,
                OfferStatus.AVAILABLE, manufacturer, cpu, "Intel Graphics", 0,
                "Windows 11 Home", 14, 300, 16, true, 512, 1, 1.2, 60.0, "sRGB 100%");
    }
}
