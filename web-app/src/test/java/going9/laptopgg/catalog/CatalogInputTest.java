package going9.laptopgg.catalog;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class CatalogInputTest {
    private final CatalogInput valid = new CatalogInput(
            " LG 모델 A ", "https://link.coupang.com/a/example", 1000000);

    @Test
    void normalizesNamesAndAcceptsOfficialShortLinks() {
        assertThat(valid.validated().name()).isEqualTo("LG 모델 A");
    }

    @Test
    void resolvesManufacturerFromNameOrSuppliedValueAndRejectsUnknownOrConflictingValues() {
        assertThat(valid.validated().manufacturer()).isEqualTo("LG");
        assertThat(new CatalogInput("Samsung 갤럭시북", valid.affiliateUrl(), 1000000)
                .validated().manufacturer()).isEqualTo("SAMSUNG");
        assertThat(withManufacturer("그램 Pro", "삼성전자").validated().manufacturer()).isEqualTo("SAMSUNG");
        assertThat(withManufacturer("그램 Pro", "lg").validated().manufacturer()).isEqualTo("LG");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CatalogInput("모델 A", valid.affiliateUrl(), 1000000).validated())
                .withMessage("제조사를 확인할 수 없어요.");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> withManufacturer("삼성전자 갤럭시북", "LG").validated())
                .withMessage("제품명의 제조사와 입력한 제조사가 일치하지 않아요.");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> withManufacturer("Samsung 갤럭시북", "Unknown").validated())
                .withMessage("제조사를 확인할 수 없어요.");
    }

    private CatalogInput withManufacturer(String name, String manufacturer) {
        return new CatalogInput(name, valid.affiliateUrl(), 1000000, null, null, null, null,
                null, null, null, null, null, null, manufacturer);
    }

    @Test
    void normalizesProductIdentityWithoutResolvingAffiliateLinksOrGuessingOmittedOptions() {
        String base = "https://www.coupang.com/vp/products/123";
        assertThat(CatalogInput.canonicalSourceProductUrl(
                "https://m.coupang.com/vm/products/123?src=share&vendorItemId=456&itemId=78"))
                .isEqualTo(base + "?itemId=78&vendorItemId=456");
        assertThat(CatalogInput.canonicalSourceProductUrl(base)).isEqualTo(base);
        assertThat(CatalogInput.canonicalSourceProductUrl(base + "?itemId=21")).isEqualTo(base + "?itemId=21");
        assertThat(CatalogInput.canonicalSourceProductUrl(" ")).isNull();
        List<String> invalid = List.of(
                valid.affiliateUrl(),
                "http://www.coupang.com/vp/products/123",
                "https://www.coupang.com.test/vp/products/123",
                base + "?itemId=12&itemId=13",
                base + "?itemId=-1",
                base + "?vendorItemId=0",
                base + "?itemId",
                base + "/other",
                "https://name@www.coupang.com/vp/products/123",
                "https://www.coupang.com:443/vp/products/123");
        for (String source : invalid) {
            CatalogInput input = withSource(source);
            assertThatIllegalArgumentException().isThrownBy(input::validated);
        }
    }

    @Test
    void rejectsMalformedLinksAndOutOfRangeSpecs() {
        List<String> malformedLinks = List.of(
                "http://link.coupang.com/a/x",
                "https://link.coupang.com.evil.example/a/x",
                "https://other.example@link.coupang.com/a/x",
                "https://link.coupang.com:8080/a/x",
                "https://link.coupang.com/",
                "//link.coupang.com/a/x");
        for (String link : malformedLinks) {
            CatalogInput input = withAffiliate(link);
            assertThatIllegalArgumentException().isThrownBy(input::validated);
        }
        List<CatalogInput> invalid = List.of(
                new CatalogInput(valid.name(), valid.affiliateUrl(), 0),
                new CatalogInput(valid.name(), valid.affiliateUrl(), valid.price(), null, null, null, null,
                        Double.NaN, null, null, null, null, null),
                new CatalogInput(valid.name(), valid.affiliateUrl(), valid.price(), null, null, 0, null,
                        null, null, null, null, null, null),
                new CatalogInput(valid.name(), valid.affiliateUrl(), valid.price(), "javascript:alert(1)",
                        null, null, null, null, null, null, null, null, null));
        for (CatalogInput input : invalid) {
            assertThatIllegalArgumentException().isThrownBy(input::validated);
        }
    }

    private CatalogInput withSource(String sourceProductUrl) {
        return new CatalogInput(valid.name(), valid.affiliateUrl(), valid.price(), null, null, null, null,
                null, null, null, null, null, sourceProductUrl, null);
    }

    private CatalogInput withAffiliate(String affiliateUrl) {
        return new CatalogInput(valid.name(), affiliateUrl, valid.price());
    }
}
