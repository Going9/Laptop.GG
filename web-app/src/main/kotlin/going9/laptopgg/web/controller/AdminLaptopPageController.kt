package going9.laptopgg.web.controller

import going9.laptopgg.application.catalog.AdminLaptopCatalog
import going9.laptopgg.application.catalog.CatalogInput
import going9.laptopgg.application.catalog.CatalogLaptop
import jakarta.servlet.http.HttpServletResponse
import going9.laptopgg.application.catalog.CatalogConflictException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.validation.BindingResult
import org.springframework.web.bind.annotation.*
import org.springframework.web.servlet.mvc.support.RedirectAttributes

@Controller
@RequestMapping("/admin/laptops")
class AdminLaptopPageController(private val catalog: AdminLaptopCatalog) {
    @GetMapping
    fun list(@RequestParam(defaultValue = "") q: String, @RequestParam(defaultValue = "active") scope: String, model: Model): String {
        model.addAttribute("q", q)
        model.addAttribute("scope", scope)
        model.addAttribute("rows", if (scope == "all") catalog.search(q) else catalog.searchActive(q))
        return "admin/laptops"
    }

    @GetMapping("/new")
    fun newLaptop(model: Model): String {
        model.addAttribute("form", AdminLaptopForm())
        return editor(null, model)
    }

    @GetMapping("/{id}")
    fun detail(@PathVariable id: Long, model: Model): String {
        model.addAttribute("row", catalog.get(id))
        return "admin/laptop-detail"
    }

    @GetMapping("/{id}/edit")
    fun edit(@PathVariable id: Long, model: Model): String {
        model.addAttribute("form", AdminLaptopForm.from(catalog.get(id)))
        return editor(id, model)
    }

    @PostMapping("", "/{id}")
    fun save(
        @PathVariable(required = false) id: Long?,
        @ModelAttribute("form") form: AdminLaptopForm,
        errors: BindingResult,
        model: Model,
        response: HttpServletResponse,
        flash: RedirectAttributes,
    ): String {
        var failureStatus = HttpServletResponse.SC_BAD_REQUEST
        if (!errors.hasErrors()) {
            try {
                val input = form.input()
                val saved = if (id == null) catalog.create(input) else catalog.update(id, input)
                flash.addFlashAttribute("notice", "상품을 저장했습니다.")
                return "redirect:/admin/laptops/${saved.id}/edit"
            } catch (_: CatalogConflictException) {
                failureStatus = HttpServletResponse.SC_CONFLICT
                errors.reject("conflictProduct", "이미 등록된 상품인지 확인해 주세요.")
            } catch (ex: IllegalArgumentException) {
                errors.reject("invalidProduct", ex.message ?: "입력값을 확인해 주세요.")
            }
        }
        response.status = failureStatus
        return editor(id, model)
    }

    @GetMapping("/{id}/display-color")
    fun editColor(@PathVariable id: Long, model: Model): String {
        val row = catalog.get(id)
        model.addAttribute("row", row)
        model.addAttribute("color", row.displayColor)
        return "admin/display-color"
    }

    @PostMapping("/{id}/display-color")
    fun saveColor(@PathVariable id: Long, @ModelAttribute("color") color: going9.laptopgg.application.catalog.DisplayColor,
        errors: BindingResult, model: Model, response: HttpServletResponse, flash: RedirectAttributes): String {
        if (!errors.hasErrors()) {
            try {
                catalog.setDisplayColor(id, color)
                flash.addFlashAttribute("notice", "화면 색 사양을 저장했습니다.")
                return "redirect:/admin/laptops/$id"
            } catch (ex: IllegalArgumentException) {
                errors.reject("invalidColor", ex.message ?: "입력값을 확인해 주세요.")
            }
        }
        response.status = HttpServletResponse.SC_BAD_REQUEST
        model.addAttribute("row", catalog.get(id))
        return "admin/display-color"
    }

    @PostMapping("/{id}/disable")
    fun disable(@PathVariable id: Long, flash: RedirectAttributes): String {
        catalog.disable(id)
        flash.addFlashAttribute("notice", "추천 노출을 중단했습니다.")
        return "redirect:/admin/laptops"
    }

    @ExceptionHandler(NoSuchElementException::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun notFound(model: Model): String {
        model.addAttribute("statusCode", 404)
        model.addAttribute("errorTitle", "상품을 찾을 수 없습니다.")
        model.addAttribute("errorMessage", "목록에서 상품을 다시 선택해 주세요.")
        return "error/application-error"
    }

    private fun editor(id: Long?, model: Model): String {
        model.addAttribute("laptopId", id)
        model.addAttribute("submitPath", if (id == null) "/admin/laptops" else "/admin/laptops/$id")
        return "admin/laptop-edit"
    }
}

class AdminLaptopForm {
    var name: String = ""
    var affiliateUrl: String = ""
    var sourceProductUrl: String? = null
    var price: Int? = null
    var imageUrl: String? = null
    var cpu: String? = null
    var ramSize: Int? = null
    var storageCapacity: Int? = null
    var weight: Double? = null
    var graphicsType: String? = null
    var recommendationReason: String? = null
    var screenSize: Int? = null
    var os: String? = null

    fun input() = CatalogInput(
        name = name.trim(), affiliateUrl = affiliateUrl.trim(), sourceProductUrl = sourceProductUrl.clean(),
        price = requireNotNull(price) { "가격을 입력해 주세요." },
        imageUrl = imageUrl.clean(), cpu = cpu.clean(), ramSize = ramSize,
        storageCapacity = storageCapacity, weight = weight, graphicsType = graphicsType.clean(),
        recommendationReason = recommendationReason.clean(), screenSize = screenSize, os = os.clean(),
    )

    private fun String?.clean() = this?.trim()?.takeIf { it.isNotEmpty() }

    companion object {
        fun from(row: CatalogLaptop) = AdminLaptopForm().apply {
            name = row.name
            affiliateUrl = row.affiliateUrl.orEmpty()
            sourceProductUrl = row.sourceProductUrl
            price = row.price
            imageUrl = row.imageUrl
            cpu = row.cpu
            ramSize = row.ramSize
            storageCapacity = row.storageCapacity
            weight = row.weight
            graphicsType = row.graphicsType
            recommendationReason = row.recommendationReason
            screenSize = row.screenSize
            os = row.os
        }
    }
}
