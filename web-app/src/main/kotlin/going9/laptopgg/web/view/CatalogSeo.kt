package going9.laptopgg.web.view

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import going9.laptopgg.web.dto.response.LaptopDetailResponse
import java.net.URI

internal const val SITE_ORIGIN = "https://laptopgg.com"

internal data class CatalogSeo(val title: String, val description: String, val url: String,
                               val type: String = "website", val image: String? = null, val json: String? = null) {
    companion object {
        private val mapper = jacksonObjectMapper()
        fun product(item: LaptopDetailResponse): CatalogSeo {
            val url = "$SITE_ORIGIN/laptops/${item.id}"
            val facts = listOfNotNull(item.cpu, item.ramSize?.let { "메모리 ${it}GB" }, item.storageCapacity?.let { "저장공간 ${it}GB" })
            val description = (listOf(item.name) + facts + listOfNotNull(item.recommendationReason)).joinToString(" · ").take(175)
            val image = item.imageUrl.takeIf { runCatching { URI(it) }.getOrNull()?.let { u -> u.scheme == "https" && u.host != null } == true }
            val data = linkedMapOf<String, Any>("@context" to "https://schema.org", "@type" to "Product",
                "name" to item.name, "url" to url, "description" to description)
            image?.let { data["image"] = it }
            // Only advertise the verified affiliate offer shown to readers. Never infer ratings, stock or a seller.
            if (item.affiliateUrl != null && item.affiliatePriceFresh && item.affiliatePriceDate != null && item.price != null && item.price > 0) {
                data["offers"] = mapOf("@type" to "Offer", "price" to item.price, "priceCurrency" to "KRW", "url" to item.affiliateUrl)
            }
            // An HTML parser recognizes a literal script end tag even inside a JSON string.
            val safeJson = mapper.writeValueAsString(data).replace("<", "\\u003c").replace(">", "\\u003e").replace("&", "\\u0026")
            return CatalogSeo("${item.name} 사양·확인 가격 | LaptopGG", description, url, "product", image, safeJson)
        }
    }
}
