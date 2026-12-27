package going9.laptopgg.catalog;

import going9.laptopgg.web.CatalogSeo;
import going9.laptopgg.web.LaptopDetailResponse;
import org.junit.jupiter.api.Test;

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
                .contains("\"@type\":\"Product\"", "\"@type\":\"Offer\"",
                        "\"price\":1200000", "\"priceCurrency\":\"KRW\"");
        assertThat(seo.json()).doesNotContain("<Link>", "& Co");

        CatalogSeo stale = CatalogSeo.product(response("Stale", "http://insecure/image.jpg",
                "https://link.coupang.com/a/example", "2026-12-22", false, 1_200_000));
        assertThat(stale.image()).isNull();
        assertThat(stale.json()).isNull();
        assertThat(stale.title()).isEqualTo("Stale 사양·확인 가격 | LaptopGG");
        assertThat(stale.description()).isEqualTo("Stale · Core Ultra · 메모리 16GB · 저장공간 512GB");

        CatalogSeo stalePrice = CatalogSeo.product(response("Stale price", "https://example.com/a.jpg",
                "https://link.coupang.com/a/example", "2026-12-22", true, 1_200_000,
                true, null));
        assertThat(stalePrice.json()).isNull();
        assertThat(stalePrice.title()).isEqualTo("Stale price 사양·확인 가격 | LaptopGG");
        assertThat(stalePrice.description()).isEqualTo("Stale price · Core Ultra · 메모리 16GB · 저장공간 512GB");

        CatalogSeo blocked = CatalogSeo.product(response("Blocked", "https://example.com/a.jpg",
                "https://link.coupang.com/a/example", "2026-12-22", true, 1_200_000,
                false, "판매 옵션이 상품 정보와 일치하지 않아요."));
        assertThat(blocked.json()).isNull();
        assertThat(blocked.title()).isEqualTo("Blocked 사양·확인 가격 | LaptopGG");
        assertThat(blocked.description()).isEqualTo("Blocked · Core Ultra · 메모리 16GB · 저장공간 512GB");

        CatalogSeo noPrice = CatalogSeo.product(response("No price", "https://example.com/a.jpg",
                "https://link.coupang.com/a/example", "2026-12-22", true, null));
        assertThat(noPrice.json()).isNull();
        assertThat(noPrice.title()).isEqualTo("No price 사양·확인 가격 | LaptopGG");
        assertThat(noPrice.description()).isEqualTo("No price · Core Ultra · 메모리 16GB · 저장공간 512GB");

        CatalogSeo zeroPrice = CatalogSeo.product(response("Zero price", "https://example.com/a.jpg",
                "https://link.coupang.com/a/example", "2026-12-22", true, 0));
        assertThat(zeroPrice.json()).isNull();
    }

    private static LaptopDetailResponse response(
            String name, String imageUrl, String affiliateUrl, String date, boolean fresh, Integer price) {
        return response(name, imageUrl, affiliateUrl, date, fresh, price, false, null);
    }

    private static LaptopDetailResponse response(
            String name, String imageUrl, String affiliateUrl, String date, boolean fresh, Integer price,
            boolean priceStale, String purchaseBlockedReason) {
        return new LaptopDetailResponse(
                10L, name, imageUrl, "Example", price,
                "인텔", "Core Ultra", "윈도우 11 홈", 14, "1920x1200", 300, 60,
                16, "LPDDR5X", false, "Intel Graphics", 0, 1, 2, 1, null, true, 60.0,
                512, 1, 1.2, affiliateUrl, DisplayColor.ofGamut("sRGB 100%"),
                true, date, fresh, priceStale, purchaseBlockedReason);
    }
}
