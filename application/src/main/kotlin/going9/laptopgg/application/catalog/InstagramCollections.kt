package going9.laptopgg.application.catalog

import java.time.LocalDate

data class InstagramPostInput(val title: String, val postCode: String, val postedOn: LocalDate, val productIds: List<Long>) {
    fun check(slug: String) {
        require(slug.matches(Regex("[a-z0-9]+(?:-[a-z0-9]+)*")) && slug.length <= 64) { "영문 소문자, 숫자, 하이픈으로 주소를 입력하세요." }
        require(title.isNotBlank() && title.length <= 120 && postCode.matches(Regex("[A-Za-z0-9_-]{4,64}"))) { "게시물 제목 또는 인스타그램 코드가 올바르지 않습니다." }
        require(productIds.size in 1..12 && productIds.all { it > 0 } && productIds.distinct().size == productIds.size) { "공개 상품 ID 1~12개를 중복 없이 입력하세요." }
    }
}
data class InstagramPost(val slug: String, val post: InstagramPostInput)
interface InstagramCollections {
    fun all(): List<InstagramPost>
    fun save(slug: String, post: InstagramPostInput): InstagramPost
    fun remove(slug: String)
}
