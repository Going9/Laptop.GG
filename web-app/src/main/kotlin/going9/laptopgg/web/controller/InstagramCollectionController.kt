package going9.laptopgg.web.controller

import going9.laptopgg.application.catalog.*
import going9.laptopgg.web.view.CatalogSeo
import going9.laptopgg.web.view.SITE_ORIGIN
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.*
import java.time.LocalDate

data class InstagramSection(val slug: String, val title: String, val date: LocalDate, val postUrl: String, val cards: List<PublicCatalogCard?>)

@Controller
internal class InstagramCollectionController(private val collections: InstagramCollections, private val catalog: PublicCatalog) {
    @GetMapping("/instagram")
    fun index(model: Model): String {
        val posts = collections.all()
        val cards = catalog.publishedByIds(posts.flatMap { it.post.productIds }.distinct()).associateBy { it.id }
        model.addAttribute("sections", posts.map { (slug, p) ->
            InstagramSection(slug, p.title, p.postedOn, "https://www.instagram.com/it.mung/p/${p.postCode}/", p.productIds.map { cards[it] })
        })
        model.addAttribute("seo", CatalogSeo("인스타에서 본 노트북 | LaptopGG", "잇뭉 인스타그램에 소개한 노트북을 게시물 순서대로 찾아보세요.", "$SITE_ORIGIN/instagram"))
        return "instagram"
    }
}

// Under the existing bearer-only catalog administration boundary.
@RestController
@RequestMapping("/api/admin/laptops/collections/instagram")
internal class InstagramCollectionAdminApi(private val collections: InstagramCollections) {
    @GetMapping fun list() = collections.all()
    @PutMapping("/{slug}") fun save(@PathVariable slug: String, @RequestBody post: InstagramPostInput) = collections.save(slug, post)
    @DeleteMapping("/{slug}") @ResponseStatus(HttpStatus.NO_CONTENT)
    fun remove(@PathVariable slug: String) = collections.remove(slug)
    @ExceptionHandler(IllegalArgumentException::class) @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalid(ex: IllegalArgumentException) = mapOf("message" to ex.message)
}
