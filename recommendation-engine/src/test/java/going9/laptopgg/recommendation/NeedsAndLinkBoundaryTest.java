package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NeedsAndLinkBoundaryTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    @Test
    void buyerNeedsValidationAndDefensiveCopies() {
        assertThatThrownBy(() -> TestSupport.needs(0, Purpose.CODING))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BuyerNeeds(100, null, Set.of(), Carry.HOME,
                Set.of(OsChoice.MACOS), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BuyerNeeds(100, Purpose.CODING, Set.of(), null,
                Set.of(OsChoice.MACOS), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BuyerNeeds(100, Purpose.CODING, Set.of(), Carry.HOME,
                Set.of(), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BuyerNeeds(100, Purpose.CODING, Set.of(), Carry.HOME,
                null, false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none())).isInstanceOf(IllegalArgumentException.class);

        Set<Purpose> secondary = new HashSet<>(Set.of(Purpose.CODING, Purpose.CAD_3D));
        Set<OsChoice> allowed = new HashSet<>(Set.of(OsChoice.MACOS));
        BuyerNeeds needs = new BuyerNeeds(1_000_000, Purpose.CODING, secondary, Carry.DAILY,
                allowed, false, Priority.BALANCED, false, null, null);
        assertThat(needs.secondaryPurposes()).containsExactly(Purpose.CAD_3D);
        assertThat(needs.required()).isEqualTo(Constraints.none());
        assertThat(needs.preferred()).isEqualTo(Constraints.none());
        secondary.add(Purpose.VIDEO_EDIT);
        allowed.add(OsChoice.MACOS);
        allowed.add(OsChoice.WINDOWS_PREINSTALLED);
        assertThat(needs.secondaryPurposes()).containsExactly(Purpose.CAD_3D);
        assertThat(needs.allowedOs()).containsExactly(OsChoice.MACOS);
        assertThatThrownBy(() -> needs.secondaryPurposes().add(Purpose.CODING))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> needs.allowedOs().add(OsChoice.WINDOWS_SELF_INSTALL))
                .isInstanceOf(UnsupportedOperationException.class);

        BuyerNeeds nullSecondary = new BuyerNeeds(1_000_000, Purpose.CODING, null, Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false, null, null);
        assertThat(nullSecondary.secondaryPurposes()).isEmpty();
    }

    @Test
    void constraintsNoneAndPolicyDefaults() {
        Constraints none = Constraints.none();
        assertThat(none.maxWeightKg()).isNull();
        assertThat(none.minRamGb()).isNull();
        assertThat(none.ramUpgradeable()).isNull();
        assertThat(none.minStorageGb()).isNull();
        assertThat(none.minScreenInch()).isNull();
        assertThat(none.maxScreenInch()).isNull();
        EnginePolicy policy = EnginePolicy.defaults();
        assertThat(policy.priceMaxAge()).isEqualTo(Duration.ofHours(48));
        assertThat(policy.windowsLicenseWon()).isNull();
        assertThat(policy.wonPerBenefitPoint()).isEqualTo(100_000);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://link.coupang.com/a/abc",
            "https://link.coupang.com/a/abc?x=1",
            "https://link.coupang.com/a/",
            "https://LINK.coupang.com/a/abc"
    })
    void acceptsPartnerLinks(String url) {
        assertThat(AffiliateLinks.isPartnerLink(url)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "http://link.coupang.com/a/abc",
            "https://link.coupang.com",
            "https://link.coupang.com/",
            "https://sub.link.coupang.com/a/abc",
            "https://link.coupang.com.evil.com/a/abc",
            "https://evil.com/link.coupang.com/a/abc",
            "https://user@link.coupang.com/a/abc",
            "https://link.coupang.com:443/a/abc",
            "https://link.coupang.com/a/abc#frag",
            "ftp://link.coupang.com/a/abc",
            "/a/abc",
            "not a url"
    })
    void rejectsInvalidPartnerLinks(String url) {
        assertThat(AffiliateLinks.isPartnerLink(url)).isFalse();
    }

    @Test
    void rejectsNullPartnerLink() {
        assertThat(AffiliateLinks.isPartnerLink(null)).isFalse();
        assertThat(AffiliateLinks.identifiesOption(null)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://www.coupang.com/vp/products/123?itemId=1&vendorItemId=2",
            "https://www.coupang.com/vp/products/123?itemId=999&vendorItemId=42&x=1",
            "https://www.coupang.com/vp/products/123?vendorItemId=42&itemId=999"
    })
    void acceptsProductOptionsWithPositiveIds(String url) {
        assertThat(AffiliateLinks.identifiesOption(url)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "https://www.coupang.com/vp/products/123",
            "https://www.coupang.com/vp/products/123?itemId=1",
            "https://www.coupang.com/vp/products/123?vendorItemId=2",
            "https://www.coupang.com/vp/products/123?itemId=0&vendorItemId=2",
            "https://www.coupang.com/vp/products/123?itemId=1&vendorItemId=0",
            "https://www.coupang.com/vp/products/123?itemId=-1&vendorItemId=2",
            "https://www.coupang.com/vp/products/123?itemId=abc&vendorItemId=2",
            "https://www.coupang.com/vp/products/123?itemId=1.5&vendorItemId=2",
            "http://www.coupang.com/vp/products/123?itemId=1&vendorItemId=2",
            "https://link.coupang.com/a/abc?itemId=1&vendorItemId=2",
            "https://www.coupang.com.evil.com/vp/products/123?itemId=1&vendorItemId=2",
            "https://user@www.coupang.com/vp/products/123?itemId=1&vendorItemId=2",
            "not a url"
    })
    void rejectsUnverifiedProductOptions(String url) {
        assertThat(AffiliateLinks.identifiesOption(url)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ChromeOS", "기타 OS", ""})
    void unknownOperatingSystemIsExcludedAsOsMismatch(String os) {
        LaptopOffer offer = TestSupport.offer(1).os(os).build();
        Recommendation recommendation = engine.recommend(TestSupport.needs(2_000_000, Purpose.DOCUMENT),
                List.of(offer), TestSupport.NOW);
        assertThat(recommendation.economical()).isEmpty();
        assertThat(recommendation.excluded()).containsEntry(Exclusion.OS_MISMATCH, 1);
    }

    @Test
    void nullOperatingSystemIsExcludedAsOsMismatch() {
        LaptopOffer offer = TestSupport.offer(1).os(null).build();
        Recommendation recommendation = engine.recommend(TestSupport.needs(2_000_000, Purpose.DOCUMENT),
                List.of(offer), TestSupport.NOW);
        assertThat(recommendation.economical()).isEmpty();
        assertThat(recommendation.excluded()).containsEntry(Exclusion.OS_MISMATCH, 1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"freedos", "Free DOS", "프리도스", "윈도우 미포함", "리눅스"})
    void freedosVariantsNeedSelfInstallChoice(String os) {
        LaptopOffer offer = TestSupport.offer(1).os(os).build();
        BuyerNeeds self = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                Set.of(OsChoice.WINDOWS_SELF_INSTALL), true, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        BuyerNeeds preinstalledOnly = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                Set.of(OsChoice.WINDOWS_PREINSTALLED), true, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        assertThat(engine.recommend(self, List.of(offer), TestSupport.NOW).economical()).isNotEmpty();
        Recommendation rejected = engine.recommend(preinstalledOnly, List.of(offer), TestSupport.NOW);
        assertThat(rejected.economical()).isEmpty();
        assertThat(rejected.excluded()).containsEntry(Exclusion.OS_MISMATCH, 1);
    }

    @Test
    void osChoicesMapToIncludedAndMissingStates() {
        LaptopOffer windows = TestSupport.offer(1).os("Windows 11 Home").build();
        LaptopOffer free = TestSupport.offer(2).os("freedos").build();
        LaptopOffer mac = TestSupport.offer(3).cpuManufacturer("애플(ARM)").cpu("M5").gpu("10코어")
                .os("macOS Tahoe").build();

        BuyerNeeds onlyPreinstalled = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(),
                Carry.HOME, Set.of(OsChoice.WINDOWS_PREINSTALLED), true, Priority.BALANCED,
                false, Constraints.none(), Constraints.none());
        assertThat(engine.recommend(onlyPreinstalled, List.of(windows, free, mac), TestSupport.NOW)
                .economical().orElseThrow().offer().id()).isEqualTo(1L);
        assertThat(engine.recommend(onlyPreinstalled, List.of(windows, free, mac), TestSupport.NOW)
                .excluded().getOrDefault(Exclusion.OS_MISMATCH, 0)).isEqualTo(2);

        BuyerNeeds onlySelf = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(),
                Carry.HOME, Set.of(OsChoice.WINDOWS_SELF_INSTALL), true, Priority.BALANCED,
                false, Constraints.none(), Constraints.none());
        assertThat(onlySelf.allowedOs()).containsExactlyInAnyOrder(
                OsChoice.WINDOWS_SELF_INSTALL, OsChoice.WINDOWS_PREINSTALLED);
        Recommendation selfRecommendation = engine.recommend(
                onlySelf, List.of(windows, free, mac), TestSupport.NOW);
        assertThat(selfRecommendation.economical().orElseThrow().offer().id()).isEqualTo(1L);
        assertThat(selfRecommendation.excluded()).containsEntry(Exclusion.OS_MISMATCH, 1);

        BuyerNeeds onlyMac = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(),
                Carry.HOME, Set.of(OsChoice.MACOS), false, Priority.BALANCED,
                false, Constraints.none(), Constraints.none());
        assertThat(engine.recommend(onlyMac, List.of(windows, free, mac), TestSupport.NOW)
                .economical().orElseThrow().offer().id()).isEqualTo(3L);
    }
}
