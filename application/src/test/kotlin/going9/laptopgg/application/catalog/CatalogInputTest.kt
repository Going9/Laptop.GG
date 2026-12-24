package going9.laptopgg.application.catalog

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatIllegalArgumentException
import org.junit.jupiter.api.Test

class CatalogInputTest {
    private val valid = CatalogInput(" 모델 A ", "https://link.coupang.com/a/example", 1000000)
    @Test fun `normalizes names and accepts official short links`() {
        assertThat(valid.validated().name).isEqualTo("모델 A")
    }
    @Test fun `normalizes product identity without resolving affiliate links or guessing omitted options`() {
        val base = "https://www.coupang.com/vp/products/123"
        assertThat(canonicalSourceProductUrl("https://m.coupang.com/vm/products/123?src=share&vendorItemId=456&itemId=78"))
            .isEqualTo("$base?itemId=78&vendorItemId=456")
        assertThat(canonicalSourceProductUrl(base)).isEqualTo(base)
        assertThat(canonicalSourceProductUrl("$base?itemId=21")).isEqualTo("$base?itemId=21")
        assertThat(canonicalSourceProductUrl(" ")).isNull()
        listOf(valid.affiliateUrl, "http://www.coupang.com/vp/products/123", "https://www.coupang.com.test/vp/products/123",
            "$base?itemId=12&itemId=13", "$base?itemId=-1", "$base?vendorItemId=0", "$base?itemId", "$base/other",
            "https://name@www.coupang.com/vp/products/123", "https://www.coupang.com:443/vp/products/123").forEach {
            assertThatIllegalArgumentException().isThrownBy { valid.copy(sourceProductUrl = it).validated() }
        }
    }

    @Test fun `rejects malformed links and out of range specs`() {
        listOf("http://link.coupang.com/a/x", "https://link.coupang.com.evil.example/a/x",
            "https://other.example@link.coupang.com/a/x", "https://link.coupang.com:8080/a/x",
            "https://link.coupang.com/", "//link.coupang.com/a/x").forEach {
            assertThatIllegalArgumentException().isThrownBy { valid.copy(affiliateUrl = it).validated() }
        }
        listOf(valid.copy(price = 0), valid.copy(weight = Double.NaN), valid.copy(ramSize = 0),
            valid.copy(imageUrl = "javascript:alert(1)")).forEach {
            assertThatIllegalArgumentException().isThrownBy { it.validated() }
        }
    }
}
