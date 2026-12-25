package going9.laptopgg.web.view

import going9.laptopgg.application.laptop.port.PriceRecord
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** One price period. x/width are percentages of the chart; [change] is null for the first known price. */
internal data class PriceStep(val date: String, val price: Int, val change: Int?, val x: String, val width: String)

internal data class PriceTrend(val steps: List<PriceStep>, val line: String, val endDot: String, val lastDate: String) {
    val first get() = steps.first()
    val current get() = steps.last()
    val lowest get() = steps.minOf { it.price }
    val highest get() = steps.maxOf { it.price }

    companion object {
        private val SEOUL = ZoneId.of("Asia/Seoul")

        /** [history] is oldest first. A price holds until the next record, so the line is stepped, not sloped. */
        fun of(history: List<PriceRecord>, checkedAt: Instant?): PriceTrend? {
            // Leaving a link and coming back records the same price twice.
            val records = history.filterIndexed { i, it -> i == 0 || it.price != history[i - 1].price }
            if (records.isEmpty()) return null
            val start = records.first().capturedAt
            val end = maxOf(records.last().capturedAt, checkedAt ?: start)
            val span = (end.toEpochMilli() - start.toEpochMilli()).coerceAtLeast(1).toDouble()
            val low = records.minOf { it.price }
            val range = (records.maxOf { it.price } - low).coerceAtLeast(1).toDouble()
            fun x(at: Instant) = (at.toEpochMilli() - start.toEpochMilli()) / span * 100
            fun y(price: Int) = number(100 - (price - low) / range * 100)
            val steps = records.mapIndexed { i, it ->
                val until = records.getOrNull(i + 1)?.capturedAt ?: end
                PriceStep(it.capturedAt.day(), it.price, records.getOrNull(i - 1)?.let { before -> it.price - before.price },
                    number(x(it.capturedAt)), number(x(until) - x(it.capturedAt)))
            }
            val line = steps.joinToString("", "M0 ${y(records.first().price)}") { "H${it.x}V${y(it.price)}" } + "H100"
            return PriceTrend(steps, line, "M100 ${y(records.last().price)}h0", end.day())
        }

        private fun Instant.day() = atZone(SEOUL).toLocalDate().toString()
        private fun number(value: Double) = String.format(Locale.ROOT, "%.2f", value)
    }
}
