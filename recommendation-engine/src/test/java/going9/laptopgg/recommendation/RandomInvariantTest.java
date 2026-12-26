package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

class RandomInvariantTest {
    private static final RecommendationEngine ENGINE = new RecommendationEngine(EnginePolicy.defaults());
    private static final Duration MAX_AGE = Duration.ofHours(48);

    @Test
    void twoThousandSeededRandomCombinationsNeverViolateRulesAndAreOrderIndependent() {
        Random random = new Random(20261225L);
        for (int iteration = 0; iteration < 2000; iteration++) {
            Instant now = TestSupport.NOW.plusSeconds(random.nextInt(86_400 * 3));
            BuyerNeeds needs = randomNeeds(random);
            List<LaptopOffer> offers = new ArrayList<>();
            for (int i = 1; i <= 6; i++) {
                offers.add(randomOffer(random, i, now));
            }
            Recommendation first = ENGINE.recommend(needs, offers, now);
            List<LaptopOffer> shuffled = new ArrayList<>(offers);
            Collections.shuffle(shuffled, new Random(iteration * 7919L + 17));
            Recommendation second = ENGINE.recommend(needs, shuffled, now);
            assertThat(second).as("shuffle invariance at iteration " + iteration).isEqualTo(first);

            int excludedCount = first.excluded().values().stream().mapToInt(Integer::intValue).sum();
            assertThat(excludedCount).isLessThanOrEqualTo(offers.size());
            first.excluded().values().forEach(count -> assertThat(count).isPositive());

            if (first.economical().isEmpty()) {
                assertThat(first.alternative()).isEmpty();
                assertThat(first.cheaperTradeoff()).isEmpty();
                assertThat(first.relaxations()).hasSizeLessThanOrEqualTo(3);
                Set<Long> offerIds = new HashSet<>();
                offers.forEach(o -> offerIds.add(o.id()));
                for (Relaxation relaxation : first.relaxations()) {
                    assertThat(relaxation.kind()).isNotNull();
                    assertThat(relaxation.value()).isNotNull();
                    assertThat(offerIds).contains(relaxation.exampleLaptopId());
                    assertThat(relaxation.exampleTotalCostWon()).isPositive();
                }
            } else {
                assertThat(first.relaxations()).isEmpty();
                Pick a = first.economical().get();
                assertValidPick(needs, a, now, first);
                assertThat(a.differences()).isEmpty();
                first.alternative().ifPresent(b -> {
                    assertValidPick(needs, b, now, first);
                    assertThat(b.totalCostWon()).isGreaterThan(a.totalCostWon());
                    assertThat(b.primaryFit().ordinal()).isGreaterThanOrEqualTo(a.primaryFit().ordinal());
                    assertThat(b.differences()).isNotEmpty();
                    if (needs.carry() == Carry.DAILY) {
                        double weight = b.offer().weightKg();
                        double aWeight = a.offer().weightKg();
                        assertThat(weight >= 2.0 - 1e-9 && weight > aWeight)
                                .as("daily B must not be 2.0kg+ and heavier than A (A="
                                        + aWeight + "kg, B=" + weight + "kg)")
                                .isFalse();
                    }
                });
            }
        }
    }

    private void assertValidPick(BuyerNeeds needs, Pick pick, Instant now, Recommendation recommendation) {
        LaptopOffer offer = pick.offer();
        assertThat(offer.active()).isTrue();
        assertThat(AffiliateLinks.isPartnerLink(offer.affiliateUrl())).isTrue();
        assertThat(AffiliateLinks.identifiesOption(offer.sourceProductUrl())).isTrue();
        assertThat(offer.offerStatus()).isEqualTo(OfferStatus.AVAILABLE);
        assertThat(offer.priceWon()).isNotNull().isGreaterThan(0);
        assertThat(offer.priceCheckedAt()).isNotNull().isBeforeOrEqualTo(now);
        assertThat(Duration.between(offer.priceCheckedAt(), now)).isLessThanOrEqualTo(MAX_AGE);
        Assessment assessment = ENGINE.assess(offer);
        assertThat(assessment.specIssues()).isEmpty();
        if (needs.carry() == Carry.DAILY) {
            assertThat(offer.weightKg()).isNotNull();
        }
        assertRequiredSatisfied(needs.required(), offer);
        assertThat(osAccepted(offer.os(), needs.allowedOs())).isTrue();
        long expectedCost = expectedTotalCost(needs, offer);
        assertThat(pick.totalCostWon()).isEqualTo(expectedCost);
        assertThat(pick.totalCostWon()).isLessThanOrEqualTo(needs.budgetWon());
        assertThat(pick.windowsCostUnknown()).isEqualTo(expectedWindowsUnknown(needs, offer));
        assertThat(pick.primaryFit()).isEqualTo(assessment.fits().get(needs.primaryPurpose()));
        assertThat(pick.primaryFit()).isIn(Fit.POSSIBLE, Fit.SUFFICIENT);
        for (Purpose purpose : needs.secondaryPurposes()) {
            assertThat(pick.fits().getOrDefault(purpose, Fit.UNKNOWN))
                    .as("secondary purpose fit " + purpose.name())
                    .isIn(Fit.POSSIBLE, Fit.SUFFICIENT);
        }
        assertThat(pick.fits()).isEqualTo(assessment.fits());
    }

    private void assertRequiredSatisfied(Constraints required, LaptopOffer offer) {
        if (required.maxWeightKg() != null) {
            assertThat(offer.weightKg()).isNotNull().isLessThanOrEqualTo(required.maxWeightKg() + 1e-9);
        }
        if (required.minRamGb() != null) {
            assertThat(offer.ramGb()).isNotNull().isGreaterThanOrEqualTo(required.minRamGb());
        }
        if (required.ramUpgradeable() != null) {
            assertThat(offer.ramUpgradeable()).isNotNull().isEqualTo(required.ramUpgradeable());
        }
        if (required.minStorageGb() != null) {
            assertThat(offer.storageGb()).isNotNull().isGreaterThanOrEqualTo(required.minStorageGb());
        }
        if (required.minScreenInch() != null) {
            assertThat(offer.screenInch()).isNotNull().isGreaterThanOrEqualTo(required.minScreenInch());
        }
        if (required.maxScreenInch() != null) {
            assertThat(offer.screenInch()).isNotNull().isLessThanOrEqualTo(required.maxScreenInch());
        }
    }

    private boolean osAccepted(String os, Set<OsChoice> allowed) {
        if (os == null) {
            return false;
        }
        String text = os.trim().toLowerCase();
        String compact = text.replaceAll("\\s+", "");
        if (compact.startsWith("macos")) {
            return allowed.contains(OsChoice.MACOS);
        }
        if (compact.contains("freedos") || compact.contains("프리도스")
                || compact.contains("미포함") || compact.contains("리눅스")
                || compact.contains("linux")) {
            return allowed.contains(OsChoice.WINDOWS_SELF_INSTALL);
        }
        if (compact.contains("윈도우") || compact.contains("windows")) {
            return allowed.contains(OsChoice.WINDOWS_PREINSTALLED);
        }
        return false;
    }

    private long expectedTotalCost(BuyerNeeds needs, LaptopOffer offer) {
        long cost = offer.priceWon();
        if (isNoOs(offer.os()) && !needs.hasWindowsLicense()
                && EnginePolicy.defaults().windowsLicenseWon() != null) {
            cost += EnginePolicy.defaults().windowsLicenseWon();
        }
        return cost;
    }

    private boolean expectedWindowsUnknown(BuyerNeeds needs, LaptopOffer offer) {
        return isNoOs(offer.os()) && !needs.hasWindowsLicense()
                && EnginePolicy.defaults().windowsLicenseWon() == null;
    }

    private boolean isNoOs(String raw) {
        if (raw == null) {
            return false;
        }
        String compact = raw.trim().toLowerCase().replaceAll("\\s+", "");
        return compact.contains("freedos") || compact.contains("프리도스")
                || compact.contains("미포함") || compact.contains("리눅스")
                || compact.contains("linux");
    }

    private BuyerNeeds randomNeeds(Random random) {
        Purpose primary = Purpose.values()[random.nextInt(Purpose.values().length)];
        Set<Purpose> secondary = EnumSet.noneOf(Purpose.class);
        for (Purpose purpose : Purpose.values()) {
            if (purpose != primary && random.nextInt(5) == 0) {
                secondary.add(purpose);
            }
        }
        Set<OsChoice> allowed = EnumSet.noneOf(OsChoice.class);
        for (OsChoice choice : OsChoice.values()) {
            if (random.nextInt(3) != 0) {
                allowed.add(choice);
            }
        }
        if (allowed.isEmpty()) {
            allowed.add(OsChoice.values()[random.nextInt(OsChoice.values().length)]);
        }
        Carry carry = Carry.values()[random.nextInt(Carry.values().length)];
        Priority priority = Priority.values()[random.nextInt(Priority.values().length)];
        Constraints required = randomConstraints(random, true);
        Constraints preferred = randomConstraints(random, false);
        int budget = 500_000 + random.nextInt(4_000_000);
        return new BuyerNeeds(budget, primary, secondary, carry, allowed,
                random.nextBoolean(), priority, random.nextBoolean(), required, preferred);
    }

    private Constraints randomConstraints(Random random, boolean required) {
        boolean weight = random.nextInt(required ? 3 : 4) == 0;
        boolean ram = random.nextInt(required ? 3 : 5) == 0;
        boolean upgrade = required && random.nextInt(4) == 0;
        boolean storage = random.nextInt(required ? 3 : 5) == 0;
        boolean screen = random.nextInt(required ? 4 : 7) == 0;
        Double maxWeight = weight ? 1.0 + random.nextInt(16) * 0.1 : null;
        Integer minRam = ram ? new int[]{8, 16, 24, 32}[random.nextInt(4)] : null;
        Boolean ramUpgradeable = upgrade ? (random.nextBoolean() ? Boolean.TRUE : Boolean.FALSE) : null;
        Integer minStorage = storage ? new int[]{256, 512, 1024}[random.nextInt(3)] : null;
        Integer minScreen = screen && random.nextBoolean() ? 13 + random.nextInt(4) : null;
        Integer maxScreen = screen && random.nextBoolean() ? 14 + random.nextInt(4) : null;
        return new Constraints(maxWeight, minRam, ramUpgradeable, minStorage, minScreen, maxScreen);
    }

    private LaptopOffer randomOffer(Random random, long id, Instant now) {
        String[][] cpus = {
                {"인텔", "255H"}, {"인텔", "125U"}, {"인텔", "120U"}, {"인텔", "N100"},
                {"인텔", "356H"}, {"AMD", "350"}, {"AMD", "430"}, {"AMD", "HX 370"},
                {"애플(ARM)", "M5"}, {"애플(ARM)", "M5 PRO"}, {"퀄컴", "X1-26-100"},
                {"인텔", null}, {"Mystery", "Mystery 1"}
        };
        String[] gpus = {
                "Intel Graphics", "RTX5060", "RTX4050", "Radeon 680M", "Arc B390",
                "10코어", "20코어", "Adreno", "Arc 130V", null, "Mystery GPU"
        };
        String[] osValues = {
                "윈도우11홈", "Windows 11 Home", "freedos", "Free DOS", "프리도스",
                "macOS Tahoe", "ChromeOS", null
        };
        String[] gamuts = {
                "sRGB 100%", "sRGB 97.9%, DCI-P3 72.2%", "DCI-P3 95%",
                "DCI-P3 99% (일반값), DCI-P3 ≥95%", "DCI-P3 120% 컬러 볼륨 (커버리지 아님)",
                "sRGB 62.5%", "NTSC 45%", "P3 (비율 미공개)", null
        };
        String[] makers = cpus[random.nextInt(cpus.length)];
        TestSupport.OfferBuilder builder = TestSupport.offer(id)
                .cpuManufacturer(makers[0]).cpu(makers[1])
                .gpu(gpus[random.nextInt(gpus.length)])
                .os(osValues[random.nextInt(osValues.length)])
                .gamut(gamuts[random.nextInt(gamuts.length)])
                .price(random.nextInt(8) == 0 ? null : (random.nextInt(10) == 0 ? 0 : 500_000 + random.nextInt(3_500_000)))
                .screen(13 + random.nextInt(6))
                .brightness(random.nextInt(5) == 0 ? null : 100 + random.nextInt(2_000))
                .ram(random.nextInt(8) == 0 ? null : new int[]{8, 16, 24, 32}[random.nextInt(4)])
                .ramUpgradeable(random.nextInt(6) == 0 ? null : random.nextBoolean())
                .storage(random.nextInt(8) == 0 ? null : new int[]{256, 512, 1024}[random.nextInt(3)])
                .weight(random.nextInt(8) == 0 ? null : 0.4 + random.nextDouble() * 3.6)
                .battery(random.nextInt(8) == 0 ? null : 10.0 + random.nextDouble() * 100.0)
                .tgp(new Integer[]{null, 0, 30, 50, 59, 60, 90, 150}[random.nextInt(8)])
                .active(random.nextInt(10) != 0)
                .status(random.nextInt(10) == 0
                        ? new OfferStatus[]{OfferStatus.SOLD_OUT, OfferStatus.MISMATCH, OfferStatus.HELD}[random.nextInt(3)]
                        : OfferStatus.AVAILABLE);
        if (random.nextInt(10) == 0) {
            builder.affiliateUrl("https://evil.com/x");
        }
        if (random.nextInt(10) == 0) {
            builder.sourceProductUrl("https://www.coupang.com/vp/products/" + id);
        }
        Instant checked;
        int roll = random.nextInt(20);
        if (roll == 0) {
            checked = null;
        } else if (roll == 1) {
            checked = now.plusSeconds(1 + random.nextInt(3600));
        } else if (roll == 2) {
            checked = now.minus(Duration.ofHours(48)).minusSeconds(1 + random.nextInt(86_400));
        } else {
            checked = now.minusSeconds(random.nextInt(48 * 3600));
        }
        builder.priceCheckedAt(checked);
        return builder.build();
    }
}
