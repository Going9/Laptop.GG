package going9.laptopgg.web.controller

import going9.laptopgg.application.catalog.PublicCatalog
import going9.laptopgg.recommendation.RecommendationUseCase
import going9.laptopgg.web.view.RecommendationUseCasePresentation
import going9.laptopgg.web.view.CatalogSeo
import going9.laptopgg.web.view.SITE_ORIGIN
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.server.ResponseStatusException

@Controller
internal class CatalogDiscoveryController(private val catalog: PublicCatalog, private val useCases: RecommendationUseCasePresentation) {
    @GetMapping("/")
    fun home(model: Model): String {
        val recent = catalog.page(0, 3)
        model.addAttribute("catalog", recent)
        model.addAttribute("seo", CatalogSeo("노트북 추천 · 가격과 사양 비교 | LaptopGG",
            "예산과 사용 목적에 맞는 노트북을 찾고, 모델별 핵심 사양과 확인한 쿠팡 가격을 비교하세요.", "$SITE_ORIGIN/"))
        return "home"
    }

    @GetMapping("/laptops")
    fun directory(@RequestParam(defaultValue = "1") page: Int,
                  @RequestParam(required = false) category: String?, model: Model): String {
        val useCase = category?.let { raw ->
            RecommendationUseCase.entries.firstOrNull { it.name == raw && it != RecommendationUseCase.NOT_SURE }
                ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        }
        if (page < 1 || (page - 1L) * 24 > Int.MAX_VALUE) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val result = catalog.page(page - 1, 24, useCase)
        if (page > 1 && page > result.pages) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        fun pageUrl(number: Int): String {
            val params = listOfNotNull(useCase?.let { "category=${it.name}" }, "page=$number".takeIf { number > 1 })
            return "/laptops" + if (params.isEmpty()) "" else params.joinToString("&", prefix = "?")
        }
        model.addAttribute("categories", useCases.options().filter { it.value != RecommendationUseCase.NOT_SURE })
        model.addAttribute("category", category)
        model.addAttribute("previousUrl", pageUrl(page - 1))
        model.addAttribute("nextUrl", pageUrl(page + 1))
        val categoryTitle = useCase?.let { " · ${useCases.label(it)}" }.orEmpty()
        model.addAttribute("catalog", result)
        model.addAttribute("page", page)
        model.addAttribute("seo", CatalogSeo("노트북 도감$categoryTitle${if (page > 1) " · ${page}페이지" else ""} | LaptopGG",
            "현재 공개 중인 노트북을 모았습니다. 모델별 확인 가격과 CPU, 메모리, 저장 공간을 비교해 보세요.", "$SITE_ORIGIN${pageUrl(page)}"))
        return "catalog"
    }

    @GetMapping("/sitemap.xml", produces = ["application/xml;charset=UTF-8"])
    @ResponseBody
    fun sitemap(): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?><urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">")
        fun loc(path: String) { append("<url><loc>$SITE_ORIGIN$path</loc></url>") }
        loc("/"); loc("/recommends"); loc("/laptops"); loc("/instagram")
        catalog.publishedIds().forEach { loc("/laptops/$it") }
        append("</urlset>")
    }

    @GetMapping("/robots.txt", produces = ["text/plain;charset=UTF-8"])
    @ResponseBody
    fun robots() = "User-agent: *\nDisallow: /admin/\nDisallow: /api/\nDisallow: /actuator/\nSitemap: $SITE_ORIGIN/sitemap.xml\n"
}
