package going9.laptopgg.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class PurchaseCheckTest {
    private final RecommendationEngine engine = new RecommendationEngine(EnginePolicy.defaults());

    private static BuyerNeeds needs(Purpose purpose, int budget) {
        return TestSupport.needs(budget, purpose);
    }

    private void assertQuestionsMatchUnknowns(PurchaseCheck check) {
        assertThat(check.sellerQuestions()).hasSize(check.unknowns().size());
        for (String question : check.sellerQuestions()) {
            assertThat(question).isNotBlank().contains("요");
            assertThat(question.contains("?") || question.contains("주세요")).isTrue();
        }
    }

    @Test
    void externalTargetCanBeBuyButIsNotPurchasable() {
        BuyerNeeds needs = needs(Purpose.DOCUMENT, 1_000_000);
        LaptopOffer target = TestSupport.offer(0).affiliateUrl(null).sourceProductUrl(null)
                .price(900_000).cpu("120U").ram(16).build();
        PurchaseCheck check = engine.check(needs, target, List.of(), TestSupport.NOW);
        assertThat(check.verdict()).isEqualTo(PurchaseCheck.Verdict.BUY);
        assertThat(check.purchasable()).isFalse();
        assertThat(check.evaluated()).isPresent();
        assertThat(check.evaluated().get().totalCostWon()).isEqualTo(900_000L);
        assertThat(check.passed()).extracting(Note::code).contains("BUDGET_OK", "OS_OK");
        assertThat(check.betterOption()).isEmpty();
        assertQuestionsMatchUnknowns(check);
    }

    @Test
    void missingPriceIsInsufficientInfo() {
        BuyerNeeds needs = needs(Purpose.DOCUMENT, 1_000_000);
        LaptopOffer target = TestSupport.offer(0).price(null).cpu("120U").ram(16).build();
        PurchaseCheck check = engine.check(needs, target, List.of(), TestSupport.NOW);
        assertThat(check.verdict()).isEqualTo(PurchaseCheck.Verdict.INSUFFICIENT_INFO);
        assertThat(check.purchasable()).isFalse();
        assertThat(check.evaluated()).isEmpty();
        assertThat(check.unknowns()).extracting(Note::code).contains("PRICE_UNKNOWN");
        assertThat(check.sellerQuestions()).anyMatch(q -> q.contains("가격"));
        assertQuestionsMatchUnknowns(check);
    }

    @Test
    void unknownRequiredRamUpgradeAsksTheExactSellerQuestion() {
        BuyerNeeds needs = new BuyerNeeds(1_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                new Constraints(null, null, true, null, null, null), Constraints.none());
        LaptopOffer target = TestSupport.offer(0).price(900_000).cpu("125U").ram(16)
                .ramUpgradeable(null).build();
        PurchaseCheck check = engine.check(needs, target, List.of(), TestSupport.NOW);
        assertThat(check.verdict()).isEqualTo(PurchaseCheck.Verdict.INSUFFICIENT_INFO);
        assertThat(check.unknowns()).extracting(Note::code).contains("RAM_UPGRADE_UNKNOWN");
        assertThat(check.sellerQuestions()).contains(
                "이 상품은 RAM을 직접 추가할 수 있나요? 빈 슬롯이 몇 개인지 알려 주세요.");
        assertThat(check.evaluated()).isPresent();
        assertQuestionsMatchUnknowns(check);
    }

    @Test
    void unknownRequiredWeightAndUnknownPrimaryFitAreInsufficientInfo() {
        BuyerNeeds weightNeeds = new BuyerNeeds(1_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false,
                new Constraints(1.8, null, null, null, null, null), Constraints.none());
        LaptopOffer noWeight = TestSupport.offer(0).price(900_000).cpu("125U").weight(null).build();
        PurchaseCheck weightCheck = engine.check(weightNeeds, noWeight, List.of(), TestSupport.NOW);
        assertThat(weightCheck.verdict()).isEqualTo(PurchaseCheck.Verdict.INSUFFICIENT_INFO);
        assertThat(weightCheck.unknowns()).extracting(Note::code).contains("WEIGHT_UNKNOWN");
        assertThat(weightCheck.sellerQuestions()).anyMatch(q -> q.contains("무게"));
        assertQuestionsMatchUnknowns(weightCheck);

        LaptopOffer noCpu = TestSupport.offer(0).price(900_000).cpu(null).ram(16).build();
        PurchaseCheck fitCheck = engine.check(needs(Purpose.DOCUMENT, 1_000_000), noCpu,
                List.of(), TestSupport.NOW);
        assertThat(fitCheck.verdict()).isEqualTo(PurchaseCheck.Verdict.INSUFFICIENT_INFO);
        assertThat(fitCheck.unknowns()).extracting(Note::code)
                .contains("CPU_UNKNOWN", "PRIMARY_FIT_UNKNOWN");
        assertThat(fitCheck.sellerQuestions()).anyMatch(q -> q.contains("CPU"));
        assertQuestionsMatchUnknowns(fitCheck);
    }

    @Test
    void specIssueIsInsufficientInfoAndNotPurchasable() {
        BuyerNeeds needs = needs(Purpose.DOCUMENT, 2_000_000);
        LaptopOffer target = TestSupport.offer(5).price(900_000).weight(0.5).screen(14).build();
        PurchaseCheck check = engine.check(needs, target, List.of(), TestSupport.NOW);
        assertThat(check.verdict()).isEqualTo(PurchaseCheck.Verdict.INSUFFICIENT_INFO);
        assertThat(check.warnings()).extracting(Note::code).contains("SPEC_ISSUE");
        assertThat(check.purchasable()).isFalse();
        assertThat(check.evaluated()).isPresent();
    }

    @Test
    void hardViolationsAreOtherOption() {
        BuyerNeeds needs = new BuyerNeeds(1_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED, false,
                new Constraints(null, 16, null, null, null, null), Constraints.none());
        LaptopOffer requiredFail = TestSupport.offer(0).affiliateUrl(null).sourceProductUrl(null)
                .price(900_000).cpu("125U").ram(8).build();
        PurchaseCheck requiredCheck = engine.check(needs, requiredFail, List.of(), TestSupport.NOW);
        assertThat(requiredCheck.verdict()).isEqualTo(PurchaseCheck.Verdict.OTHER_OPTION);
        assertThat(requiredCheck.warnings()).extracting(Note::code).contains("REQUIRED_RAM_FAILED");

        LaptopOffer osFail = TestSupport.offer(0).price(900_000).cpu("125U").ram(16)
                .os("freedos").build();
        PurchaseCheck osCheck = engine.check(needs, osFail, List.of(), TestSupport.NOW);
        assertThat(osCheck.verdict()).isEqualTo(PurchaseCheck.Verdict.OTHER_OPTION);
        assertThat(osCheck.warnings()).extracting(Note::code).contains("OS_MISMATCH");

        LaptopOffer over = TestSupport.offer(0).price(1_100_000).cpu("125U").ram(16).build();
        PurchaseCheck budgetCheck = engine.check(needs, over, List.of(), TestSupport.NOW);
        assertThat(budgetCheck.verdict()).isEqualTo(PurchaseCheck.Verdict.OTHER_OPTION);
        assertThat(budgetCheck.warnings()).extracting(Note::code).contains("OVER_BUDGET");

        BuyerNeeds gameNeeds = needs(Purpose.HEAVY_GAME, 2_000_000);
        LaptopOffer weak = TestSupport.offer(0).price(900_000).cpu("125U").ram(16)
                .gpu("Intel Graphics").build();
        PurchaseCheck gameCheck = engine.check(gameNeeds, weak, List.of(), TestSupport.NOW);
        assertThat(gameCheck.verdict()).isEqualTo(PurchaseCheck.Verdict.OTHER_OPTION);
        assertThat(gameCheck.warnings()).extracting(Note::code).contains("PRIMARY_FIT_INSUFFICIENT");
    }

    @Test
    void betterOptionRequiresTenPercentCheaperAndSameOrBetterFit() {
        BuyerNeeds needs = needs(Purpose.DOCUMENT, 2_000_000);
        LaptopOffer target = TestSupport.offer(0).price(1_000_000).cpu("125U").ram(16).build();
        LaptopOffer onlyNinePercent = TestSupport.offer(2).price(910_000).cpu("125U").ram(16).build();
        PurchaseCheck noBetter = engine.check(needs, target, List.of(onlyNinePercent), TestSupport.NOW);
        assertThat(noBetter.verdict()).isEqualTo(PurchaseCheck.Verdict.BUY);
        assertThat(noBetter.betterOption()).isEmpty();

        LaptopOffer tenPercent = TestSupport.offer(2).price(900_000).cpu("125U").ram(16).build();
        PurchaseCheck better = engine.check(needs, target, List.of(tenPercent), TestSupport.NOW);
        assertThat(better.verdict()).isEqualTo(PurchaseCheck.Verdict.OTHER_OPTION);
        assertThat(better.betterOption()).isPresent();
        assertThat(better.betterOption().get().id()).isEqualTo(2L);

        BuyerNeeds codingNeeds = needs(Purpose.CODING, 2_000_000);
        LaptopOffer strongTarget = TestSupport.offer(0).price(1_000_000).cpu("125U").ram(16)
                .storage(512).build();
        LaptopOffer weakerCheaper = TestSupport.offer(2).price(500_000).cpu("120U").ram(16)
                .storage(512).build();
        PurchaseCheck weaker = engine.check(codingNeeds, strongTarget, List.of(weakerCheaper), TestSupport.NOW);
        assertThat(weaker.verdict()).isNotEqualTo(PurchaseCheck.Verdict.OTHER_OPTION);
        assertThat(weaker.betterOption()).isEmpty();
    }

    @Test
    void conditionalCasesCoverPossiblePreferredAndWindowsPurchase() {
        BuyerNeeds codingNeeds = needs(Purpose.CODING, 2_000_000);
        LaptopOffer possible = TestSupport.offer(0).price(900_000).cpu("120U").ram(16)
                .storage(256).build();
        PurchaseCheck possibleCheck = engine.check(codingNeeds, possible, List.of(), TestSupport.NOW);
        assertThat(possibleCheck.verdict()).isEqualTo(PurchaseCheck.Verdict.CONDITIONAL);
        assertThat(possibleCheck.warnings()).extracting(Note::code).contains("PRIMARY_FIT_POSSIBLE");

        BuyerNeeds preferredNeeds = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.allOf(OsChoice.class), false, Priority.BALANCED, false, Constraints.none(),
                new Constraints(1.6, null, null, null, null, null));
        LaptopOffer heavy = TestSupport.offer(0).price(900_000).cpu("125U").weight(1.7).build();
        PurchaseCheck preferredCheck = engine.check(preferredNeeds, heavy, List.of(), TestSupport.NOW);
        assertThat(preferredCheck.verdict()).isEqualTo(PurchaseCheck.Verdict.CONDITIONAL);
        assertThat(preferredCheck.warnings()).extracting(Note::code).contains("PREFERRED_WEIGHT");

        BuyerNeeds selfNeeds = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.of(OsChoice.WINDOWS_SELF_INSTALL), false, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        LaptopOffer freedos = TestSupport.offer(0).price(900_000).cpu("125U").ram(16)
                .os("freedos").build();
        PurchaseCheck windowsCheck = engine.check(selfNeeds, freedos, List.of(), TestSupport.NOW);
        assertThat(windowsCheck.verdict()).isEqualTo(PurchaseCheck.Verdict.CONDITIONAL);
        assertThat(windowsCheck.warnings()).extracting(Note::code)
                .contains("WINDOWS_PURCHASE_REQUIRED");
        assertThat(windowsCheck.unknowns()).extracting(Note::code).contains("WINDOWS_COST_UNKNOWN");
        assertThat(windowsCheck.evaluated().orElseThrow().windowsCostUnknown()).isTrue();
        assertQuestionsMatchUnknowns(windowsCheck);

        BuyerNeeds licensed = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(), Carry.HOME,
                EnumSet.of(OsChoice.WINDOWS_SELF_INSTALL), true, Priority.BALANCED, false,
                Constraints.none(), Constraints.none());
        PurchaseCheck licensedCheck = engine.check(licensed, freedos, List.of(), TestSupport.NOW);
        assertThat(licensedCheck.verdict()).isEqualTo(PurchaseCheck.Verdict.BUY);
        assertThat(licensedCheck.evaluated().orElseThrow().windowsCostUnknown()).isFalse();
    }

    @Test
    void secondaryPurposeInsufficientIsOtherOptionNotBuy() {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(Purpose.HEAVY_GAME),
                Carry.HOME, EnumSet.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED,
                false, Constraints.none(), Constraints.none());
        LaptopOffer weak = TestSupport.offer(5).price(900_000).cpu("255H")
                .gpu("Intel Graphics").ram(16).storage(512).os("Windows 11 Home").build();
        PurchaseCheck check = engine.check(needs, weak, List.of(), TestSupport.NOW);
        assertThat(check.verdict()).isEqualTo(PurchaseCheck.Verdict.OTHER_OPTION);
        assertThat(check.warnings()).extracting(Note::code).contains("SECONDARY_FIT_INSUFFICIENT");
    }

    @Test
    void secondaryPurposeUnknownIsInsufficientInfo() {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(Purpose.LIGHT_GAME),
                Carry.HOME, EnumSet.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED,
                false, Constraints.none(), Constraints.none());
        LaptopOffer unknown = TestSupport.offer(5).price(900_000).cpu("120U")
                .gpu(null).ram(16).storage(512).os("Windows 11 Home").build();
        PurchaseCheck check = engine.check(needs, unknown, List.of(), TestSupport.NOW);
        assertThat(check.verdict()).isEqualTo(PurchaseCheck.Verdict.INSUFFICIENT_INFO);
        assertThat(check.unknowns()).extracting(Note::code).contains("PURPOSE_UNKNOWN");
        assertThat(check.sellerQuestions()).anyMatch(question -> question.contains("부가 용도"));
    }

    @Test
    void secondaryPurposeSatisfiedCanStillBeBuy() {
        BuyerNeeds needs = new BuyerNeeds(2_000_000, Purpose.DOCUMENT, Set.of(Purpose.CODING),
                Carry.HOME, EnumSet.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED,
                false, Constraints.none(), Constraints.none());
        LaptopOffer strong = TestSupport.offer(5).price(900_000).cpu("255H")
                .gpu("Intel Graphics").ram(16).storage(512).os("Windows 11 Home").build();
        PurchaseCheck check = engine.check(needs, strong, List.of(), TestSupport.NOW);
        assertThat(check.verdict()).isEqualTo(PurchaseCheck.Verdict.BUY);
        assertThat(check.warnings()).extracting(Note::code)
                .doesNotContain("SECONDARY_FIT_INSUFFICIENT");
    }

    @Test
    void purchasableOnlyForRegisteredFreshEligibleTarget() {
        BuyerNeeds needs = needs(Purpose.DOCUMENT, 2_000_000);
        LaptopOffer fresh = TestSupport.offer(5).price(900_000).cpu("125U").ram(16).build();
        PurchaseCheck freshCheck = engine.check(needs, fresh, List.of(), TestSupport.NOW);
        assertThat(freshCheck.purchasable()).isTrue();
        assertThat(freshCheck.verdict()).isEqualTo(PurchaseCheck.Verdict.BUY);

        LaptopOffer stale = TestSupport.offer(5).price(900_000).cpu("125U").ram(16)
                .priceCheckedAt(TestSupport.NOW.minus(Duration.ofHours(60))).build();
        PurchaseCheck staleCheck = engine.check(needs, stale, List.of(), TestSupport.NOW);
        assertThat(staleCheck.purchasable()).isFalse();
        assertThat(staleCheck.verdict()).isEqualTo(PurchaseCheck.Verdict.CONDITIONAL);
        assertThat(staleCheck.warnings()).extracting(Note::code).contains("PRICE_STALE");
        assertThat(staleCheck.warnings()).anyMatch(note -> note.text().contains("가격"));

        LaptopOffer soldOut = TestSupport.offer(5).price(900_000).cpu("125U").ram(16)
                .status(OfferStatus.SOLD_OUT).build();
        PurchaseCheck soldOutCheck = engine.check(needs, soldOut, List.of(), TestSupport.NOW);
        assertThat(soldOutCheck.purchasable()).isFalse();
        assertThat(soldOutCheck.verdict()).isEqualTo(PurchaseCheck.Verdict.OTHER_OPTION);
        assertThat(soldOutCheck.warnings()).extracting(Note::code).contains("OFFER_STATUS");
        assertThat(soldOutCheck.warnings()).anyMatch(note -> note.text().contains("품절"));

        for (OfferStatus status : List.of(OfferStatus.MISMATCH, OfferStatus.HELD)) {
            PurchaseCheck statusCheck = engine.check(needs,
                    TestSupport.offer(5).price(900_000).cpu("125U").ram(16).status(status).build(),
                    List.of(), TestSupport.NOW);
            assertThat(statusCheck.verdict()).isEqualTo(PurchaseCheck.Verdict.OTHER_OPTION);
            assertThat(statusCheck.warnings()).extracting(Note::code).contains("OFFER_STATUS");
        }

        LaptopOffer unverifiedOption = TestSupport.offer(5).price(900_000).cpu("125U").ram(16)
                .sourceProductUrl("https://www.coupang.com/vp/products/5").build();
        PurchaseCheck optionCheck = engine.check(needs, unverifiedOption, List.of(), TestSupport.NOW);
        assertThat(optionCheck.verdict()).isEqualTo(PurchaseCheck.Verdict.CONDITIONAL);
        assertThat(optionCheck.warnings()).extracting(Note::code).contains("OPTION_UNVERIFIED");
        assertThat(optionCheck.warnings()).anyMatch(note -> note.text().contains("옵션"));

        LaptopOffer inactive = TestSupport.offer(5).price(900_000).cpu("125U").ram(16)
                .active(false).build();
        assertThat(engine.check(needs, inactive, List.of(), TestSupport.NOW).verdict())
                .isNotEqualTo(PurchaseCheck.Verdict.BUY);
        LaptopOffer invalidLink = TestSupport.offer(5).price(900_000).cpu("125U").ram(16)
                .affiliateUrl("https://evil.example/a").build();
        assertThat(engine.check(needs, invalidLink, List.of(), TestSupport.NOW).verdict())
                .isNotEqualTo(PurchaseCheck.Verdict.BUY);

        LaptopOffer external = TestSupport.offer(0).price(900_000).cpu("125U").ram(16).build();
        assertThat(engine.check(needs, external, List.of(), TestSupport.NOW).purchasable()).isFalse();
        assertThat(engine.check(needs, external, List.of(), TestSupport.NOW).verdict())
                .isEqualTo(PurchaseCheck.Verdict.BUY);
    }
}
