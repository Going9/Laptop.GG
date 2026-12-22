package going9.laptopgg.application.catalog

import java.net.URI

class CatalogConflictException : IllegalArgumentException("이미 다른 상품에 등록된 파트너스 링크입니다.")

interface AdminLaptopCatalog {
    fun search(query: String): List<CatalogLaptop>
    fun searchActive(query: String): List<CatalogLaptop>
    fun get(id: Long): CatalogLaptop
    fun create(input: CatalogInput): CatalogLaptop
    fun update(id: Long, input: CatalogInput): CatalogLaptop
    fun attachOffer(id: Long, offer: CatalogOffer): CatalogLaptop
    fun setImage(id: Long, imageUrl: String): CatalogLaptop
    fun setDisplayColor(id: Long, color: DisplayColor): CatalogLaptop
    fun disable(id: Long)
}

fun interface CatalogProjection {
    fun refresh(laptopId: Long)
}

data class CatalogImage(val imageUrl: String)

data class CatalogOffer(val affiliateUrl: String, val price: Int, val recommendationReason: String? = null)

data class CatalogInput(
    val name: String,
    val affiliateUrl: String,
    val price: Int,
    val imageUrl: String? = null,
    val cpu: String? = null,
    val ramSize: Int? = null,
    val storageCapacity: Int? = null,
    val weight: Double? = null,
    val graphicsType: String? = null,
    val recommendationReason: String? = null,
    val screenSize: Int? = null, val os: String? = null,
) {
    fun validated(): CatalogInput {
        val cleaned = copy(name = name.trim(), affiliateUrl = affiliateUrl.trim(),
            imageUrl = imageUrl.clean(), cpu = cpu.clean(), graphicsType = graphicsType.clean(),
            recommendationReason = recommendationReason.clean(), os = os.clean())
        with(cleaned) {
            require(name.length in 1..255) { "제품명은 1~255자로 입력해 주세요." }
            val link = secureUri(affiliateUrl)
            require(affiliateUrl.length <= 2048 && link?.host.equals("link.coupang.com", true) &&
                link?.path?.let { it.length > 1 } == true) { "link.coupang.com의 HTTPS 파트너스 링크를 입력해 주세요." }
            imageUrl?.let(::validatedCatalogImage)
            require(price > 0) { "가격은 0원보다 커야 합니다." }
            require(ramSize == null || ramSize in 1..2048) { "메모리 용량을 확인해 주세요." }
            require(storageCapacity == null || storageCapacity in 1..131072) { "저장장치 용량을 확인해 주세요." }
            require(weight == null || (weight > 0 && weight <= 20)) { "무게(kg)를 확인해 주세요." }
            require(screenSize == null || screenSize in 1..30) { "화면 크기를 확인해 주세요." }
            require(listOf(cpu, graphicsType, os).all { it == null || it.length <= 255 }) { "사양은 항목별 255자 이하로 입력해 주세요." }
            require(recommendationReason == null || recommendationReason.length <= 1000) { "추천 이유는 1000자 이하로 입력해 주세요." }
        }
        return cleaned
    }

    private fun String?.clean(): String? = this?.trim()?.takeIf(String::isNotEmpty)
}

fun validatedCatalogImage(value: String): String = value.trim().also {
    require(it.length in 1..255 && secureUri(it) != null) { "이미지 주소는 255자 이하 HTTPS 주소여야 합니다." }
}

private fun secureUri(value: String): URI? = runCatching { URI(value) }.getOrNull()?.takeIf {
        it.scheme.equals("https", true) && it.host != null && it.rawUserInfo == null &&
            it.port == -1 && it.rawFragment == null
    }

data class CatalogLaptop(
    val id: Long, val name: String, val affiliateUrl: String?, val price: Int?,
    val imageUrl: String?, val cpu: String?, val ramSize: Int?, val storageCapacity: Int?,
    val weight: Double?, val graphicsType: String?, val recommendationReason: String?, val active: Boolean,
    val screenSize: Int? = null, val os: String? = null,
    val displayColor: DisplayColor = DisplayColor(),
)
