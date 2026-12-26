package going9.laptopgg.web.view;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProductImageUrlsTest {
    @Test
    void upgradesCoupangRemoteSizeWithoutChangingOtherUrls() {
        assertThat(ProductImageUrls.upgradeCoupang(
                "https://thumbnail7.coupangcdn.com/thumbnails/remote/212x212ex/image/retail/a.jpg"))
                .isEqualTo("https://thumbnail7.coupangcdn.com/thumbnails/remote/640x640ex/image/retail/a.jpg");
        assertThat(ProductImageUrls.upgradeCoupang(
                "https://thumbnail7.coupangcdn.com/thumbnails/remote/320x320/image/retail/a.jpg?v=1"))
                .isEqualTo("https://thumbnail7.coupangcdn.com/thumbnails/remote/640x640ex/image/retail/a.jpg?v=1");
        assertThat(ProductImageUrls.upgradeCoupang("https://example.com/thumbnails/remote/212x212ex/a.jpg"))
                .isEqualTo("https://example.com/thumbnails/remote/212x212ex/a.jpg");
        assertThat(ProductImageUrls.upgradeCoupang(null)).isNull();
        assertThat(ProductImageUrls.resolve("")).isEqualTo("/image-placeholder.svg");
        assertThat(ProductImageUrls.resolve("/ui/laptop.svg")).isEqualTo("/ui/laptop.svg");
    }
}
