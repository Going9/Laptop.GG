package going9.laptopgg.web.view

import org.springframework.stereotype.Component

@Component
internal class RecommendationPresetCatalog {
    fun budgetPresets(): List<Int> {
        return listOf(1_000_000, 1_500_000, 2_500_000)
    }

    fun weightPresets(): List<Double> {
        return listOf(1.2, 1.5, 2.0)
    }
}
