package going9.laptopgg.web.controller

import going9.laptopgg.application.recommendation.RecommendLaptopsUseCase
import going9.laptopgg.web.dto.request.LaptopRecommendationRequest
import going9.laptopgg.web.view.RecommendationPageModelFactory
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.util.MultiValueMap
import org.springframework.web.bind.annotation.RequestParam

@Controller
internal class RecommendationPageController(
    private val recommendLaptopsUseCase: RecommendLaptopsUseCase,
    private val recommendationPageModelFactory: RecommendationPageModelFactory,
) {
    @GetMapping("/recommends")
    fun showRecommendationForm(model: Model, @ModelAttribute request: LaptopRecommendationRequest = LaptopRecommendationRequest()): String {
        model.addAttribute("seo", going9.laptopgg.web.view.CatalogSeo("LaptopGG · 노트북 추천",
            "예산, 휴대 무게, 화면 크기와 사용 목적을 선택하고 조건에 맞는 노트북을 추천받으세요.",
            "${going9.laptopgg.web.view.SITE_ORIGIN}/recommends"))
        model.addAttribute("laptopRecommendationRequest", request)
        model.addAttribute("recommendationPage", recommendationPageModelFactory.formPage(request))
        return "recommendation-form"
    }

    @PostMapping("/recommends")
    fun recommendLaptops(
        @ModelAttribute laptopRecommendationRequest: LaptopRecommendationRequest,
        @RequestParam(defaultValue = "0") page: Int?,
        @RequestParam(defaultValue = "10") size: Int?,
        @RequestParam parameters: MultiValueMap<String, String>,
        model: Model,
    ): String {
        val pageQuery = pageQueryFrom(page, size, parameters["sort"])
        val recommendedLaptops = recommendLaptopsUseCase
            .recommend(laptopRecommendationRequest.toQuery(), pageQuery)
        model.addAttribute("laptopRecommendationRequest", laptopRecommendationRequest)
        model.addAttribute(
            "recommendationPage",
            recommendationPageModelFactory.resultPage(
                request = laptopRecommendationRequest,
                recommendedLaptops = recommendedLaptops,
                pageQuery = pageQuery,
            ),
        )

        return "recommendation-list"
    }
}
