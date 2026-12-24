package going9.laptopgg.web.controller

import going9.laptopgg.application.catalog.AdminLaptopCatalog
import going9.laptopgg.application.catalog.CatalogOffer
import going9.laptopgg.application.catalog.CatalogInput
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import going9.laptopgg.application.catalog.CatalogConflictException

@RestController
@RequestMapping("/api/admin/laptops")
internal class AdminLaptopApiController(private val catalog: AdminLaptopCatalog) {
    @GetMapping fun list(@RequestParam(defaultValue = "") q: String) = catalog.search(q)
    @GetMapping("/{id}") fun get(@PathVariable id: Long) = catalog.get(id)
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    fun create(@RequestBody input: CatalogInput) = catalog.create(input)
    @PutMapping("/{id}") fun update(@PathVariable id: Long, @RequestBody input: CatalogInput) = catalog.update(id, input)
    @PatchMapping("/{id}/offer") fun attachOffer(@PathVariable id: Long, @RequestBody offer: CatalogOffer) = catalog.attachOffer(id, offer)
    @PutMapping("/{id}/source")
    fun setSource(@PathVariable id: Long, @RequestBody source: going9.laptopgg.application.catalog.CatalogSource) =
        catalog.setSource(id, source)
    @PatchMapping("/{id}/image")
    fun setImage(@PathVariable id: Long, @RequestBody image: going9.laptopgg.application.catalog.CatalogImage) =
        catalog.setImage(id, image.imageUrl)
    @PutMapping("/{id}/display-color")
    fun displayColor(@PathVariable id: Long, @RequestBody input: going9.laptopgg.application.catalog.DisplayColor) =
        catalog.setDisplayColor(id, input)

    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    fun disable(@PathVariable id: Long) = catalog.disable(id)

    @ExceptionHandler(IllegalArgumentException::class) @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalid(ex: IllegalArgumentException) = mapOf("message" to ex.message)
    @ExceptionHandler(NoSuchElementException::class) @ResponseStatus(HttpStatus.NOT_FOUND)
    fun missing(ex: NoSuchElementException) = mapOf("message" to ex.message)
    @ExceptionHandler(CatalogConflictException::class) @ResponseStatus(HttpStatus.CONFLICT)
    fun conflict() = mapOf("message" to "등록 정보가 다른 변경과 충돌했습니다.")
}
