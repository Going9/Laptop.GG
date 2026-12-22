package going9.laptopgg.application.catalog

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatIllegalArgumentException
import org.junit.jupiter.api.Test

class CatalogInputTest {
    private val valid = CatalogInput(" 모델 A ", "https://link.coupang.com/a/example", 1000000)
    @Test fun `normalizes names and accepts official short links`() {
        assertThat(valid.validated().name).isEqualTo("모델 A")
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
