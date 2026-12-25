package going9.laptopgg.catalog;

import going9.laptopgg.web.CatalogSeo;
import going9.laptopgg.web.LaptopDetailResponse;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogSeoTest {
    @Test
    void productSeoAdvertisesOnlyFreshActiveOffersAndEscapesScriptTerminators() {
        LaptopDetailResponse item = response("Example <Link> & Co", "https://example.com/laptop.jpg",
                "https://link.coupang.com/a/example", "2026-12-22", true, 1_200_000);

        CatalogSeo seo = CatalogSeo.product(item);

        assertThat(seo.title()).isEqualTo("Example <Link> & Co 사양·확인 가격 | LaptopGG");
        assertThat(seo.url()).isEqualTo("https://laptopgg.com/laptops/10");
        assertThat(seo.description()).startsWith("Example <Link> & Co · Core Ultra · 메모리 16GB · 저장공간 512GB");
        assertThat(seo.image()).isEqualTo("https://example.com/laptop.jpg");
        assertThat(seo.json())
                .contains("\\u003cLink\\u003e", "\\u0026")
                .contains("\"price\":1200000", "\"priceCurrency\":\"KRW\"");
        assertThat(seo.json()).doesNotContain("<Link>", "& Co");

        CatalogSeo stale = CatalogSeo.product(response("Stale", "http://insecure/image.jpg",
                "https://link.coupang.com/a/example", "2026-12-22", false, 1_200_000));
        assertThat(stale.image()).isNull();
        assertThat(stale.json()).doesNotContain("\"offers\"", "\"image\"");

        CatalogSeo stalePrice = CatalogSeo.product(response("Stale price", "https://example.com/a.jpg",
                "https://link.coupang.com/a/example", "2026-12-22", true, 1_200_000,
                true, null));
        assertThat(stalePrice.json()).doesNotContain("\"offers\"");

        CatalogSeo blocked = CatalogSeo.product(response("Blocked", "https://example.com/a.jpg",
                null, null, false, 1_200_000, false, "판매 옵션이 상품 정보와 일치하지 않아요."));
        assertThat(blocked.json()).doesNotContain("\"offers\"");
    }

    private static LaptopDetailResponse response(
            String name, String imageUrl, String affiliateUrl, String date, boolean fresh, Integer price) {
        return response(name, imageUrl, affiliateUrl, date, fresh, price, false, null);
    }

    private static LaptopDetailResponse response(
            String name, String imageUrl, String affiliateUrl, String date, boolean fresh, Integer price,
            boolean priceStale, String purchaseBlockedReason) {
        return new LaptopDetailResponse(
                10L, name, imageUrl, "Example", "/laptops/10", price,
                "인텔", "Core Ultra", "윈도우 11 홈", 14, "1920x1200", 300, 60,
                16, "LPDDR5X", false, "Intel Graphics", 0, 1, 2, 1, null, true, 60.0,
                512, 1, 1.2, List.of("사무/인강용"), affiliateUrl, DisplayColor.ofGamut("sRGB 100%"),
                true, date, fresh, priceStale, purchaseBlockedReason);
    }
}
