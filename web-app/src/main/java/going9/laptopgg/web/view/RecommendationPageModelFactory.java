package going9.laptopgg.web.view;

import going9.laptopgg.advice.AdviceService;
import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.catalog.LaptopDisplayTextPolicy;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.recommendation.Assessment;
import going9.laptopgg.recommendation.BenefitKind;
import going9.laptopgg.recommendation.BuyerNeeds;
import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.Constraints;
import going9.laptopgg.recommendation.Difference;
import going9.laptopgg.recommendation.Exclusion;
import going9.laptopgg.recommendation.Fit;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Pick;
import going9.laptopgg.recommendation.Priority;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.recommendation.Recommendation;
import going9.laptopgg.recommendation.RecommendationEngine;
import going9.laptopgg.recommendation.Relaxation;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class RecommendationPageModelFactory {
    private static final Set<String> REDUNDANT_REASON_CODES =
            Set.of("PRIMARY_FIT_OK", "SECONDARY_FIT_OK", "OS_INCLUDED");
    private final AdviceService advice;
    private final PublicCatalog catalog;
    private final RecommendationEngine engine;

    public RecommendationPageModelFactory(AdviceService advice, PublicCatalog catalog, RecommendationEngine engine) {
        this.advice = advice;
        this.catalog = catalog;
        this.engine = engine;
    }

    public RecommendationFormPageModel formPage() {
        List<RecommendationFormPageModel.Option> purposes = new ArrayList<>();
        for (Purpose purpose : Purpose.values()) {
            purposes.add(new RecommendationFormPageModel.Option(purpose.name(),
                    Labels.needsPurpose(purpose), Labels.needsPurposeDescription(purpose)));
        }
        List<RecommendationFormPageModel.Option> carries = List.of(
                new RecommendationFormPageModel.Option("DAILY", "매일 들고 다녀요", "가벼운 무게를 우선해요."),
                new RecommendationFormPageModel.Option("SOMETIMES", "가끔 들고 다녀요", "무게와 성능을 함께 봐요."),
                new RecommendationFormPageModel.Option("HOME", "거의 집에서 써요", "무게 부담을 덜 봐요."));
        List<RecommendationFormPageModel.Option> osOptions = List.of(
                new RecommendationFormPageModel.Option("WINDOWS_PREINSTALLED", "윈도우가 설치된 제품만", "윈도우가 포함된 제품만 봐요."),
                new RecommendationFormPageModel.Option("WINDOWS_SELF_INSTALL", "윈도우를 직접 설치할 수 있어요", "프리도스 제품도 괜찮아요."),
                new RecommendationFormPageModel.Option("MACOS", "맥북도 괜찮아요", "macOS 제품도 함께 봐요."));
        List<RecommendationFormPageModel.Option> priorities = List.of(
                new RecommendationFormPageModel.Option("BALANCED", "균형", "성능과 무게를 함께 봐요."),
                new RecommendationFormPageModel.Option("PERFORMANCE", "성능 우선", "CPU·GPU 차이를 크게 봐요."),
                new RecommendationFormPageModel.Option("PORTABILITY", "휴대성 우선", "무게 차이를 크게 봐요."));
        List<RecommendationFormPageModel.Option> mustOptions = List.of(
                new RecommendationFormPageModel.Option("weight", "최대 무게", null),
                new RecommendationFormPageModel.Option("ram", "최소 RAM", null),
                new RecommendationFormPageModel.Option("ramUpgrade", "RAM 증설 가능", null),
                new RecommendationFormPageModel.Option("storage", "최소 저장 공간", null),
                new RecommendationFormPageModel.Option("screen", "화면 크기 범위", null));
        return new RecommendationFormPageModel(purposes, carries, osOptions, priorities, mustOptions,
                List.of(80, 100, 120, 150, 200, 300), List.of(1.2, 1.5, 2.0));
    }

    public RecommendationResultPageModel resultPage(NeedsForm form) {
        NeedsForm effective = NeedsSanitizer.copyWithoutPrimary(form);
        List<String> errors = effective.validate();
        if (!errors.isEmpty()) {
            return new RecommendationResultPageModel(form, List.of(), null, formUrl(effective),
                    null, null, null, null, null, null, null, null,
                    List.of(), List.of(), null, List.of(), List.of(), errors);
        }
        BuyerNeeds needs = effective.toBuyerNeeds();
        List<LaptopOffer> offers = advice.engineOffers();
        Recommendation recommendation = offers == null ? null : advice.recommend(needs, offers);
        if (recommendation == null) {
            recommendation = advice.recommend(needs);
        }
        Pick a = recommendation.economical().orElse(null);
        Pick b = recommendation.alternative().orElse(null);
        List<Long> ids = new ArrayList<>();
        if (a != null) ids.add(a.offer().id());
        if (b != null) ids.add(b.offer().id());
        Map<Long, PublicCatalogCard> cards = catalog.cardsByIds(ids);
        RecommendationPickView aView = a == null ? null : pickView(a, cards, null);
        RecommendationPickView bView = b == null ? null
                : pickView(b, cards, a == null ? null : a.offer());
        Long priceDifference = a != null && b != null ? b.totalCostWon() - a.totalCostWon() : null;

        RecommendationResultPageModel.DifferenceBandView band = null;
        if (a != null && b != null) {
            List<Difference> rawDifferences = b.differences().stream()
                    .filter(difference -> !"price".equals(difference.field()))
                    .toList();
            List<DifferenceView> better = rawDifferences.stream()
                    .filter(difference -> difference.direction() == Difference.Direction.BETTER)
                    .map(difference -> DifferenceView.from(difference, a.offer(), b.offer())).toList();
            List<DifferenceView> worse = rawDifferences.stream()
                    .filter(difference -> difference.direction() == Difference.Direction.WORSE)
                    .map(difference -> DifferenceView.from(difference, a.offer(), b.offer())).toList();
            List<DifferenceView> neutral = rawDifferences.stream()
                    .filter(difference -> difference.direction() == Difference.Direction.NEUTRAL)
                    .map(difference -> DifferenceView.from(difference, a.offer(), b.offer())).toList();
            long delta = b.totalCostWon() - a.totalCostWon();
            band = new RecommendationResultPageModel.DifferenceBandView(
                    String.format(Locale.KOREA, "%,d원", delta) + " 더 내면",
                    better, worse, neutral,
                    differenceAdvice(needs, delta, rawDifferences,
                            recommendation.alternativeBenefit().orElse(null)));
        }

        List<ExclusionReasonView> noResultReasons = a == null ? topExclusions(recommendation) : List.of();
        Integer windowsLicenseWon = advice.policy() == null ? null : advice.policy().windowsLicenseWon();
        List<RelaxationSuggestionView> relaxations = new ArrayList<>();
        for (Relaxation relaxation : recommendation.relaxations()) {
            relaxations.add(relaxationView(effective, needs, windowsLicenseWon, relaxation));
        }
        RelaxationSuggestionView cheaperTradeoff = recommendation.cheaperTradeoff()
                .map(relaxation -> cheaperTradeoffView(effective, needs, windowsLicenseWon,
                        relaxation, offers))
                .orElse(null);
        List<ConditionAdjustmentView> adjustments = adjustments(effective, recommendation, offers).stream()
                .filter(adjustment -> adjustment.changed() && adjustment.adjustedAName() != null)
                .toList();
        if (adjustments.size() > 5) adjustments = adjustments.subList(0, 5);
        String osKey = needs.allowedOs().stream()
                .sorted(Comparator.comparingInt(Enum::ordinal))
                .map(Enum::name)
                .collect(Collectors.joining(","));
        return new RecommendationResultPageModel(
                form,
                conditionSummary(needs),
                conditionLine(needs),
                formUrl(effective),
                needs.primaryPurpose().name(),
                needs.budgetWon(),
                needs.carry().name(),
                osKey,
                aView,
                bView,
                priceDifference,
                band,
                noResultReasons,
                List.copyOf(relaxations),
                cheaperTradeoff,
                adjustments,
                selectedPurposes(needs),
                List.of());
    }

    private static List<String> selectedPurposes(BuyerNeeds needs) {
        List<Purpose> purposes = new ArrayList<>();
        purposes.add(needs.primaryPurpose());
        needs.secondaryPurposes().stream()
                .sorted(Comparator.comparingInt(Enum::ordinal))
                .filter(purpose -> !purposes.contains(purpose))
                .forEach(purposes::add);
        return purposes.stream().map(Enum::name).toList();
    }

    private static List<ExclusionReasonView> topExclusions(Recommendation recommendation) {
        return recommendation.excluded().entrySet().stream()
                .filter(entry -> entry.getValue() > 0)
                .sorted(Comparator.<Map.Entry<Exclusion, Integer>>comparingInt(Map.Entry::getValue)
                        .reversed()
                        .thenComparingInt(entry -> entry.getKey().ordinal()))
                .limit(3)
                .map(entry -> ExclusionReasonView.of(entry.getKey(), entry.getValue()))
                .toList();
    }

    private static String conditionLine(BuyerNeeds needs) {
        List<String> parts = new ArrayList<>();
        List<String> purposes = new ArrayList<>();
        purposes.add(Labels.needsPurpose(needs.primaryPurpose()));
        needs.secondaryPurposes().stream()
                .sorted(Comparator.comparingInt(Enum::ordinal))
                .map(Labels::needsPurpose)
                .forEach(purposes::add);
        parts.add(String.join(", ", purposes));
        parts.add("최대 " + Labels.wonShort(needs.budgetWon()));
        parts.add(Labels.carry(needs.carry()));
        parts.add(String.join(", ", osSummaryLabels(needs)));
        return String.join(" · ", parts);
    }

    private static List<String> osSummaryLabels(BuyerNeeds needs) {
        List<String> os = new ArrayList<>();
        if (needs.allowedOs().contains(OsChoice.WINDOWS_SELF_INSTALL)) {
            os.add("윈도우 직접 설치 가능");
        } else if (needs.allowedOs().contains(OsChoice.WINDOWS_PREINSTALLED)) {
            os.add("윈도우 포함");
        }
        if (needs.allowedOs().contains(OsChoice.MACOS)) {
            os.add("macOS");
        }
        return os;
    }

    private static String differenceAdvice(
            BuyerNeeds needs,
            long delta,
            List<Difference> differences,
            BenefitKind benefit
    ) {
        String saving = String.format(Locale.KOREA, "%,d원", delta);
        if (benefit != null) {
            return switch (benefit) {
                case GPU -> graphicsAdvice(needs, saving);
                case WEIGHT -> weightAdvice(needs, saving);
                case WINDOWS -> "윈도우를 따로 설치하기 싫다면 B, 지금 성능으로 충분하다면 A로 "
                        + saving + "을 아낼 수 있어요.";
                case PRIMARY_FIT -> "주 용도에 더 맞는 제품을 원한다면 B, 지금 성능으로 충분하다면 A로 "
                        + saving + "을 아낼 수 있어요.";
                case SECONDARY_PURPOSE -> "함께 쓰는 용도에 더 맞는 제품을 원한다면 B, 지금 성능으로 충분하다면 A로 "
                        + saving + "을 아낼 수 있어요.";
                case CPU -> "처리 속도가 더 빠른 제품을 원한다면 B, 지금 성능으로 충분하다면 A로 "
                        + saving + "을 아낼 수 있어요.";
                case RAM -> "RAM이 더 넉넉한 제품을 원한다면 B, 지금 사양으로 충분하다면 A로 "
                        + saving + "을 아낼 수 있어요.";
                case STORAGE -> "저장 공간이 더 넉넉한 제품을 원한다면 B, 지금 사양으로 충분하다면 A로 "
                        + saving + "을 아낼 수 있어요.";
                case PREFERENCE -> "조건에 더 잘 맞는 제품을 원한다면 B, 지금 조건으로 충분하다면 A로 "
                        + saving + "을 아낼 수 있어요.";
                case BATTERY -> "배터리가 더 오래가는 제품을 원한다면 B, 지금 성능으로 충분하다면 A로 "
                        + saving + "을 아낼 수 있어요.";
            };
        }
        return fallbackAdvice(needs, saving, differences);
    }

    private static String graphicsAdvice(BuyerNeeds needs, String saving) {
        List<Purpose> purposes = new ArrayList<>();
        purposes.add(needs.primaryPurpose());
        needs.secondaryPurposes().stream()
                .sorted(Comparator.comparingInt(Enum::ordinal))
                .forEach(purposes::add);
        Purpose graphics = purposes.stream()
                .filter(p -> p == Purpose.LIGHT_GAME || p == Purpose.HEAVY_GAME
                        || p == Purpose.VIDEO_EDIT || p == Purpose.CAD_3D)
                .findFirst()
                .orElse(needs.primaryPurpose());
        String wish = switch (graphics) {
            case LIGHT_GAME, HEAVY_GAME -> "더 높은 그래픽 설정으로 게임하고 싶다면";
            case VIDEO_EDIT -> "더 높은 그래픽 성능으로 영상 편집을 하고 싶다면";
            case CAD_3D -> "더 높은 그래픽 성능으로 CAD·3D 작업을 하고 싶다면";
            default -> "더 높은 그래픽 성능이 필요하다면";
        };
        return wish + " B, 지금 성능으로 충분하다면 A로 " + saving + "을 아낼 수 있어요.";
    }

    private static String weightAdvice(BuyerNeeds needs, String saving) {
        if (needs.carry() == Carry.DAILY) {
            return "매일 들고 다닌다면 B, 주로 집에서 쓴다면 A로 " + saving + "을 아낼 수 있어요.";
        }
        if (needs.carry() == Carry.SOMETIMES) {
            if (needs.priority() == Priority.PORTABILITY) {
                return "가볍게 들고 다니고 싶다면 B, 가격을 아끼고 싶다면 A로 " + saving + "을 아낼 수 있어요.";
            }
            return "자주 들고 다닌다면 B, 가끔 쓴다면 A로 " + saving + "을 아낼 수 있어요.";
        }
        return "더 가벼운 제품을 원한다면 B, 가격을 아끼고 싶다면 A로 " + saving + "을 아낼 수 있어요.";
    }

    private static String fallbackAdvice(BuyerNeeds needs, String saving, List<Difference> differences) {
        boolean bLighter = differences.stream().anyMatch(
                d -> "weight".equals(d.field()) && d.direction() == Difference.Direction.BETTER);
        boolean bHeavier = differences.stream().anyMatch(
                d -> "weight".equals(d.field()) && d.direction() == Difference.Direction.WORSE);
        boolean hasOtherBetter = differences.stream().anyMatch(
                d -> !"weight".equals(d.field()) && d.direction() == Difference.Direction.BETTER);
        boolean hasBetter = differences.stream().anyMatch(d -> d.direction() == Difference.Direction.BETTER);
        boolean hasWorse = differences.stream().anyMatch(d -> d.direction() == Difference.Direction.WORSE);
        if (needs.carry() == Carry.DAILY) {
            if (bLighter) {
                return "매일 들고 다닌다면 B, 주로 집에서 쓴다면 A로 " + saving + "을 아낼 수 있어요.";
            }
            if (bHeavier) {
                return "매일 들고 다닌다면 A, 주로 집에서 쓴다면 B를 고를 수 있어요.";
            }
        }
        if (needs.carry() == Carry.HOME) {
            if (hasBetter) {
                return "주로 집에서 쓴다면 B, 가끔 들고 다닌다면 A로 " + saving + "을 아낼 수 있어요.";
            }
            return "주로 집에서 쓴다면 A로 " + saving + "을 아낼 수 있어요.";
        }
        if (bLighter && hasOtherBetter) {
            return "자주 들고 다닌다면 B, 가끔 쓴다면 A로 " + saving + "을 아낼 수 있어요.";
        }
        if (needs.priority() == Priority.PORTABILITY && (bLighter || bHeavier)) {
            if (bLighter) {
                return "가볍게 들고 다니고 싶다면 B, 가격을 아끼고 싶다면 A로 " + saving + "을 아낼 수 있어요.";
            }
            return "가볍게 들고 다니고 싶다면 A, 조금 더 쓰더라도 다른 점이 필요하다면 B를 고를 수 있어요.";
        }
        if (hasBetter) {
            return "더 나은 사양이 필요하다면 B, 가격이 중요하다면 A로 " + saving + "을 아낼 수 있어요.";
        }
        if (hasWorse) {
            return "B의 달라진 점이 필요 없다면 A로 " + saving + "을 아낼 수 있어요.";
        }
        return "예산을 아끼고 싶다면 A, 조금 더 쓰고 싶다면 B를 고를 수 있어요.";
    }

    public RecommendationPickView pickView(Pick pick) {
        Map<Long, PublicCatalogCard> cards = catalog.cardsByIds(List.of(pick.offer().id()));
        return pickView(pick, cards, null);
    }

    private RecommendationPickView pickView(Pick pick, Map<Long, PublicCatalogCard> cards,
                                            LaptopOffer baseOffer) {
        LaptopOffer offer = pick.offer();
        PublicCatalogCard card = cards.get(offer.id());
        Assessment assessment = engine.assess(offer);
        List<PurposeFitView> fits = Arrays.stream(Purpose.values())
                .map(purpose -> PurposeFitView.of(purpose, pick.fits().getOrDefault(purpose, Fit.UNKNOWN)))
                .toList();
        String affiliateUrl = advice.eligible(offer) ? offer.affiliateUrl() : null;
        String os = LaptopDisplayTextPolicy.humanizeOs(offer.os());
        String cpu = LaptopDisplayTextPolicy.cpuLabel(offer.cpuManufacturer(), offer.cpu());
        return new RecommendationPickView(
                offer.id(),
                offer.name(),
                offer.modelFamily(),
                offer.priceWon(),
                pick.totalCostWon(),
                pick.windowsCostUnknown(),
                pick.primaryFit().name(),
                Labels.fit(pick.primaryFit()),
                assessment.cpuTier(),
                assessment.gpuTier(),
                fits,
                pick.reasons().stream()
                        .filter(reason -> !REDUNDANT_REASON_CODES.contains(reason.code()))
                        .limit(2)
                        .map(NoteView::from)
                        .toList(),
                pick.cautions().stream().map(NoteView::from).toList(),
                pick.unknowns().stream().map(NoteView::from).toList(),
                pick.differences().stream()
                        .map(difference -> DifferenceView.from(difference, baseOffer, offer)).toList(),
                affiliateUrl,
                card == null ? null : card.imageUrl(),
                cpu,
                offer.gpu(),
                offer.ramGb(),
                offer.storageGb(),
                offer.screenInch(),
                offer.weightKg(),
                os,
                card == null ? null : LaptopDisplayTextPolicy.resolutionLabel(card.resolution()),
                card == null ? null : card.getPriceDateText(),
                "/laptops/" + offer.id(),
                specLine(offer, os, cpu));
    }

    private static String specLine(LaptopOffer offer, String os, String cpu) {
        List<String> parts = new ArrayList<>();
        if (cpu != null && !cpu.isBlank()) parts.add(cpu);
        if (offer.gpu() != null && !offer.gpu().isBlank()) parts.add(offer.gpu());
        if (offer.ramGb() != null) parts.add("RAM " + offer.ramGb() + "GB");
        if (offer.storageGb() != null) parts.add(offer.storageGb() + "GB");
        if (offer.screenInch() != null) parts.add(offer.screenInch() + "형");
        if (offer.weightKg() != null) parts.add(compact(offer.weightKg()) + "kg");
        if (os != null && !os.isBlank()) parts.add(os);
        return parts.isEmpty() ? "사양 정보를 확인하지 못했어요." : String.join(" · ", parts);
    }

    private List<String> conditionSummary(BuyerNeeds needs) {
        List<String> summary = new ArrayList<>();
        summary.add("예산 " + String.format(Locale.KOREA, "%,d원", needs.budgetWon()));
        summary.add("주 용도 " + Labels.purpose(needs.primaryPurpose()));
        for (Purpose purpose : needs.secondaryPurposes().stream()
                .sorted(Comparator.comparingInt(Enum::ordinal)).toList()) {
            summary.add("부가 용도 " + Labels.purpose(purpose));
        }
        summary.add(switch (needs.carry()) {
            case DAILY -> "매일 휴대";
            case SOMETIMES -> "가끔 휴대";
            case HOME -> "거의 집에서 사용";
        });
        summary.add("운영체제 " + String.join(", ", osSummaryLabels(needs)));
        if (needs.hasWindowsLicense()) summary.add("윈도우 라이선스 보유");
        summary.add("우선순위 " + switch (needs.priority()) {
            case BALANCED -> "균형";
            case PERFORMANCE -> "성능";
            case PORTABILITY -> "휴대성";
        });
        if (needs.carryCharger()) summary.add("충전기 함께 휴대");
        addConstraints(summary, "필수", needs.required());
        addConstraints(summary, "선호", needs.preferred());
        return List.copyOf(summary);
    }

    private static void addConstraints(List<String> summary, String prefix, Constraints constraints) {
        List<String> items = new ArrayList<>();
        if (constraints.maxWeightKg() != null) items.add("무게 " + compact(constraints.maxWeightKg()) + "kg 이하");
        if (constraints.minRamGb() != null) items.add("RAM " + constraints.minRamGb() + "GB 이상");
        if (constraints.ramUpgradeable() != null) items.add("RAM 증설 " + (constraints.ramUpgradeable() ? "가능" : "불가"));
        if (constraints.minStorageGb() != null) items.add("저장 공간 " + constraints.minStorageGb() + "GB 이상");
        if (constraints.minScreenInch() != null) items.add("화면 " + constraints.minScreenInch() + "형 이상");
        if (constraints.maxScreenInch() != null) items.add("화면 " + constraints.maxScreenInch() + "형 이하");
        if (!items.isEmpty()) summary.add(prefix + " 조건 " + String.join(", ", items));
    }

    private RelaxationSuggestionView relaxationView(
            NeedsForm original, BuyerNeeds needs, Integer windowsLicenseWon, Relaxation relaxation) {
        NeedsForm changed = applyRelaxation(original.copy(), relaxation.kind(), relaxation.value());
        String url = changed == null ? null : resultUrl(changed);
        return new RelaxationSuggestionView(
                relaxation.kind().name(),
                Labels.relaxation(relaxation, needs.hasWindowsLicense(), windowsLicenseWon),
                url,
                relaxation.value(),
                relaxation.exampleLaptopId(),
                relaxation.exampleTotalCostWon());
    }

    private RelaxationSuggestionView cheaperTradeoffView(
            NeedsForm original, BuyerNeeds needs, Integer windowsLicenseWon,
            Relaxation relaxation, List<LaptopOffer> offers) {
        RelaxationSuggestionView base = relaxationView(original, needs, windowsLicenseWon, relaxation);
        String name = laptopName(relaxation.exampleLaptopId(), offers);
        String label = tradeoffSentence(relaxation, name, relaxation.exampleTotalCostWon());
        return new RelaxationSuggestionView(
                base.kind(), label, base.resultUrl(), base.value(),
                base.exampleLaptopId(), base.exampleTotalCostWon());
    }

    private String laptopName(long id, List<LaptopOffer> offers) {
        if (offers != null) {
            for (LaptopOffer offer : offers) {
                if (offer != null && offer.id() == id && offer.name() != null) {
                    return offer.name();
                }
            }
        }
        if (catalog == null) return null;
        Map<Long, PublicCatalogCard> cards = catalog.cardsByIds(List.of(id));
        PublicCatalogCard card = cards == null ? null : cards.get(id);
        return card == null ? null : card.name();
    }

    private static String tradeoffSentence(Relaxation relaxation, String name, long totalCostWon) {
        String price = String.format(Locale.KOREA, "%,d원", totalCostWon);
        String target = name == null || name.isBlank() ? price + "까지 내려가요." : name + ", " + price + "까지 내려가요.";
        String prefix = switch (relaxation.kind()) {
            case SECONDARY_PURPOSE -> {
                Purpose purpose = parsePurpose(relaxation.value());
                yield (purpose == null ? relaxation.value() : Labels.purpose(purpose)) + "을 빼면 ";
            }
            case HEAVIER -> "무게를 덜 따지면 ";
            case PREFERRED_CONDITION -> preferredConditionPrefix(relaxation.value());
            default -> "조건을 바꾸면 ";
        };
        return prefix + target;
    }

    private static String preferredConditionPrefix(String field) {
        return switch (field == null ? "" : field) {
            case "maxWeightKg" -> "무게 기준을 낮추면 ";
            case "minRamGb" -> "RAM 기준을 낮추면 ";
            case "ramUpgradeable" -> "RAM 증설 조건을 빼면 ";
            case "minStorageGb" -> "저장 공간 기준을 낮추면 ";
            case "minScreenInch", "maxScreenInch" -> "화면 크기 조건을 넓히면 ";
            default -> "선호 조건을 양보하면 ";
        };
    }

    private List<ConditionAdjustmentView> adjustments(NeedsForm form, Recommendation original,
                                                      List<LaptopOffer> offers) {
        List<ConditionAdjustmentView> views = new ArrayList<>();
        boolean hasResult = original.economical().isPresent();
        Integer budget = form.effectiveBudgetWon();
        if (hasResult && budget != null && budget > 100_000) {
            NeedsForm changed = form.copy();
            changed.setBudget(String.valueOf(budget - 100_000));
            views.add(adjustment("lower-budget", "예산을 10만원 낮추면", changed, original, offers));
        }
        if (hasResult) {
            Double requestedWeight = form.effectiveMaxWeightValue();
            Double weightBaseline = requestedWeight;
            if (weightBaseline == null) {
                Pick recommendedA = original.economical().orElse(null);
                weightBaseline = recommendedA == null ? null : recommendedA.offer().weightKg();
            }
            if (weightBaseline != null) {
                double next = Math.max(0.1, Math.round((weightBaseline - 0.2) * 100.0) / 100.0);
                NeedsForm changed = form.copy();
                changed.setMaxWeight(compact(next));
                changed.setMaxWeightKg(null);
                List<String> must = new ArrayList<>(changed.getMust());
                if (!must.contains("weight")) must.add("weight");
                changed.setMust(must);
                views.add(adjustment("lighter", "더 가벼운 제품을 찾으면", changed, original, offers));
            }
        }
        if (hasGamePurpose(form)) {
            NeedsForm changed = form.copy();
            Purpose primary = changed.effectivePurpose();
            List<String> also = new ArrayList<>();
            for (String value : changed.getAlso()) {
                Purpose parsed = parsePurpose(value);
                if (parsed != Purpose.LIGHT_GAME && parsed != Purpose.HEAVY_GAME) also.add(value);
            }
            changed.setAlso(also);
            changed.setUseCase(null);
            if (primary == Purpose.LIGHT_GAME || primary == Purpose.HEAVY_GAME) {
                changed.setPurpose(Purpose.DOCUMENT.name());
            } else if (primary != null) {
                changed.setPurpose(primary.name());
            }
            views.add(adjustment("remove-games", "게임을 하지 않으면", changed, original, offers));
        }
        boolean hasSelfInstallAndRaiseBudget = original.relaxations().stream()
                .anyMatch(relaxation -> relaxation.kind()
                        == Relaxation.Kind.ALLOW_SELF_INSTALL_AND_RAISE_BUDGET);
        if (!form.effectiveOsChoices().contains(OsChoice.WINDOWS_SELF_INSTALL)
                && !hasSelfInstallAndRaiseBudget) {
            NeedsForm changed = form.copy();
            List<String> os = new ArrayList<>(changed.getOs());
            if (!os.contains("WINDOWS_SELF_INSTALL")) os.add("WINDOWS_SELF_INSTALL");
            changed.setOs(os);
            views.add(adjustment("windows-self-install", "윈도우를 직접 설치하면", changed, original, offers));
        }
        if (hasResult && !isEnabled(form.getCharger())) {
            NeedsForm changed = form.copy();
            changed.setCharger("true");
            views.add(adjustment("include-charger", "충전기도 들고 다니면", changed, original, offers));
        }
        return List.copyOf(views);
    }

    private static boolean hasGamePurpose(NeedsForm form) {
        Purpose primary = form.effectivePurpose();
        if (primary == Purpose.LIGHT_GAME || primary == Purpose.HEAVY_GAME) {
            return true;
        }
        for (String value : form.getAlso()) {
            Purpose parsed = parsePurpose(value);
            if (parsed == Purpose.LIGHT_GAME || parsed == Purpose.HEAVY_GAME) {
                return true;
            }
        }
        return false;
    }

    private static boolean isEnabled(String raw) {
        if (raw == null) return false;
        return Set.of("true", "1", "on", "yes", "y")
                .contains(raw.trim().toLowerCase(Locale.ROOT));
    }

    private ConditionAdjustmentView adjustment(String key, String label, NeedsForm changed,
                                               Recommendation original, List<LaptopOffer> offers) {
        Recommendation adjusted = null;
        try {
            if (changed.validate().isEmpty()) {
                adjusted = offers == null
                        ? advice.recommend(changed)
                        : advice.recommend(changed.toBuyerNeeds(), offers);
                if (adjusted == null) {
                    adjusted = advice.recommend(changed);
                }
            }
        } catch (RuntimeException ex) {
            adjusted = null;
        }
        Pick originalA = original.economical().orElse(null);
        Pick adjustedA = adjusted == null ? null : adjusted.economical().orElse(null);
        String url = resultUrl(changed);
        if ("include-charger".equals(key)) {
            return new ConditionAdjustmentView(
                    key, label, url, false, "비교 불가", null, null,
                    "충전기 무게가 확인된 제품이 없어 비교하지 못해요");
        }
        if (originalA == null && adjustedA == null) {
            return new ConditionAdjustmentView(
                    key, label, url, false, "없음", null, null,
                    "그래도 맞는 제품이 없어요");
        }
        boolean changedResult = !samePick(originalA, adjustedA);
        if (!changedResult) {
            return new ConditionAdjustmentView(
                    key, label, url, false, "같음",
                    adjustedA == null ? null : adjustedA.offer().name(),
                    adjustedA == null ? null : adjustedA.totalCostWon(),
                    "결과가 같아요");
        }
        String resultText = adjustedA == null
                ? "조건에 맞는 제품이 없어요"
                : adjustedA.offer().name() + ", "
                        + String.format(Locale.KOREA, "%,d원", adjustedA.totalCostWon()) + "으로 바뀌어요";
        return new ConditionAdjustmentView(
                key,
                label,
                url,
                true,
                "바뀜",
                adjustedA == null ? null : adjustedA.offer().name(),
                adjustedA == null ? null : adjustedA.totalCostWon(),
                resultText);
    }

    private static boolean samePick(Pick left, Pick right) {
        if (left == null || right == null) return left == right;
        return left.offer().id() == right.offer().id() && left.totalCostWon() == right.totalCostWon();
    }

    private NeedsForm applyRelaxation(NeedsForm changed, Relaxation.Kind kind, String value) {
        switch (kind) {
            case RAISE_BUDGET -> changed.setBudget(value);
            case ALLOW_SELF_INSTALL_AND_RAISE_BUDGET -> {
                addOs(changed, "WINDOWS_SELF_INSTALL");
                changed.setBudget(value);
            }
            case ALLOW_SELF_INSTALL -> addOs(changed, "WINDOWS_SELF_INSTALL");
            case ALLOW_MACOS -> addOs(changed, "MACOS");
            case RAISE_WEIGHT -> {
                changed.setMaxWeight(value);
                changed.setMaxWeightKg(null);
            }
            case DROP_RAM_UPGRADE -> {
                changed.setRamUpgrade("");
                removeMust(changed, "ramUpgrade");
            }
            case LOWER_RAM -> changed.setMinRam(value);
            case LOWER_STORAGE -> changed.setMinStorage(value);
            case WIDEN_SCREEN -> {
                Integer relaxed = parseIntOrNull(value);
                if (relaxed == null) return null;
                Integer currentMin = changed.effectiveMinScreen();
                Integer currentMax = changed.effectiveMaxScreen();
                Integer newMin = currentMin;
                Integer newMax = currentMax;
                if (currentMin != null && relaxed < currentMin) newMin = relaxed;
                else if (currentMax != null && relaxed > currentMax) newMax = relaxed;
                else if (currentMin != null) newMin = relaxed;
                else newMax = relaxed;
                changed.setScreenSizes(new ArrayList<>());
                changed.setMinScreen(newMin == null ? null : String.valueOf(newMin));
                changed.setMaxScreen(newMax == null ? null : String.valueOf(newMax));
            }
            case HEAVIER -> changed.setCarry("HOME");
            case SECONDARY_PURPOSE -> {
                Purpose remove = parsePurpose(value);
                List<String> also = new ArrayList<>();
                for (String item : changed.getAlso()) {
                    if (parsePurpose(item) != remove) also.add(item);
                }
                changed.setAlso(also);
            }
            case PREFERRED_CONDITION -> waivePreferred(changed, value);
        }
        if (!changed.validate().isEmpty()) return null;
        return changed;
    }

    private static void waivePreferred(NeedsForm form, String value) {
        switch (value == null ? "" : value) {
            case "maxWeightKg" -> {
                form.setMaxWeight(null);
                form.setMaxWeightKg(null);
            }
            case "minRamGb" -> form.setMinRam(null);
            case "ramUpgradeable" -> form.setRamUpgrade(null);
            case "minStorageGb" -> form.setMinStorage(null);
            case "minScreenInch" -> {
                Integer max = form.effectiveMaxScreen();
                form.setScreenSizes(new ArrayList<>());
                form.setMinScreen(null);
                form.setMaxScreen(max == null ? null : String.valueOf(max));
            }
            case "maxScreenInch" -> {
                Integer min = form.effectiveMinScreen();
                form.setScreenSizes(new ArrayList<>());
                form.setMinScreen(min == null ? null : String.valueOf(min));
                form.setMaxScreen(null);
            }
            default -> {
            }
        }
    }

    private static void addOs(NeedsForm form, String value) {
        List<String> os = new ArrayList<>(form.getOs());
        if (!os.contains(value)) os.add(value);
        form.setOs(os);
    }

    private static void removeMust(NeedsForm form, String value) {
        List<String> must = new ArrayList<>(form.getMust());
        must.remove(value);
        form.setMust(must);
    }

    private static Purpose parsePurpose(String value) {
        if (value == null) return null;
        try {
            return Purpose.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public String resultUrl(NeedsForm form) {
        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        form.toQueryParams().forEach((key, values) -> params.put(key, new ArrayList<>(values)));
        return UriComponentsBuilder.fromPath("/recommends/result")
                .queryParams(params)
                .build()
                .encode()
                .toUriString();
    }

    public String formUrl(NeedsForm form) {
        NeedsForm effective = NeedsSanitizer.copyWithoutPrimary(form);
        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        effective.toQueryParams().forEach((key, values) -> params.put(key, new ArrayList<>(values)));
        if (params.isEmpty()) return "/recommends";
        return UriComponentsBuilder.fromPath("/recommends")
                .queryParams(params)
                .build()
                .encode()
                .toUriString();
    }

    public String relaxationResultUrl(NeedsForm original, Relaxation relaxation) {
        NeedsForm effective = NeedsSanitizer.copyWithoutPrimary(original);
        NeedsForm changed = applyRelaxation(effective, relaxation.kind(), relaxation.value());
        return changed == null ? null : resultUrl(changed);
    }

    private static Integer parseIntOrNull(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Integer.valueOf(raw.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String compact(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}
