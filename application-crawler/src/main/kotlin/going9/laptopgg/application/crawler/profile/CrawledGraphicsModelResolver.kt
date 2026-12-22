package going9.laptopgg.application.crawler.profile

import going9.laptopgg.recommendation.profile.GpuClassifier

class CrawledGraphicsModelResolver {
    private val gpuClassifier = GpuClassifier()

    fun isIntegrated(graphicsKind: String?, graphicsModel: String?): Boolean {
        return gpuClassifier.isIntegratedGraphics(graphicsKind, graphicsModel)
    }
}
