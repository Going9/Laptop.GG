package going9.laptopgg.web.view

import going9.laptopgg.application.laptop.port.PriceRecord
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant

class PriceTrendTest {
    private fun at(price: Int, time: String) = PriceRecord(price, Instant.parse(time))

    @Test
    fun `each price holds until the next change and the last one until the last check`() {
        val trend = PriceTrend.of(listOf(at(200, "2026-12-01T00:00:00Z"), at(100, "2026-12-02T00:00:00Z"),
            at(150, "2026-12-04T00:00:00Z")), Instant.parse("2026-12-05T00:00:00Z"))!!

        assertThat(trend.line).isEqualTo("M0 0.00H0.00V0.00H25.00V100.00H75.00V50.00H100")
        assertThat(trend.endDot).isEqualTo("M100 50.00h0")
        assertThat(trend.steps.map { it.change }).containsExactly(null, -100, 50)
        assertThat(trend.steps.map { it.x to it.width }).containsExactly("0.00" to "25.00", "25.00" to "50.00", "75.00" to "25.00")
        assertThat(listOf(trend.current.price, trend.lowest, trend.highest)).containsExactly(150, 100, 200)
    }

    @Test
    fun `repeated prices merge and dates use Korean time`() {
        val trend = PriceTrend.of(listOf(at(100, "2026-12-01T16:00:00Z"), at(100, "2026-12-03T00:00:00Z")), null)!!

        assertThat(trend.steps).hasSize(1)
        assertThat(trend.first.date).isEqualTo("2026-12-02")
        assertThat(PriceTrend.of(emptyList(), Instant.now())).isNull()
    }

    @Test
    fun `changes recorded at the same instant still produce finite coordinates`() {
        val now = "2026-12-01T00:00:00Z"
        assertThat(PriceTrend.of(listOf(at(200, now), at(100, now)), Instant.parse(now))!!.line).doesNotContain("NaN", "Infinity")
    }
}
