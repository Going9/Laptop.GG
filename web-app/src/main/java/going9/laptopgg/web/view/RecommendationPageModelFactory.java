package going9.laptopgg.web.view;

import going9.laptopgg.advice.AdviceService;
import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.catalog.LaptopDisplayTextPolicy;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.recommendation.BenefitKind;
import going9.laptopgg.recommendation.BuyerNeeds;
import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.Condition;
import going9.laptopgg.recommendation.Difference;
import going9.laptopgg.recommendation.Exclusion;
import going9.laptopgg.recommendation.Fit;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.Note;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Pick;
import going9.laptopgg.recommendation.Priority;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.recommendation.Recommendation;
import going9.laptopgg.recommendation.Relaxation;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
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

    public RecommendationPageModelFactory(AdviceService advice, PublicCatalog catalog) {
        this.advice = advice;
        this.catalog = catalog;
    }

    public RecommendationFormPageModel formPage() {
        List<RecommendationFormPageModel.Option> purposes = new ArrayList<>();
        for (Purpose purpose : Purpose.values()) {
            purposes.add(new RecommendationFormPageModel.Option(purpose.name(), Labels.needsPurpose(purpose)));
        }
        List<RecommendationFormPageModel.Option> carries = List.of(
                new RecommendationFormPageModel.Option("DAILY", "매일 들고 다녀요"),
                new RecommendationFormPageModel.Option("SOMETIMES", "가끔 들고 다녀요"),
                new RecommendationFormPageModel.Option("HOME", "거의 집에서 써요"));
        List<RecommendationFormPageModel.Option> osOptions = List.of(
                new RecommendationFormPageModel.Option("WINDOWS_PREINSTALLED", "윈도우가 설치된 제품만"),
                new RecommendationFormPageModel.Option("WINDOWS_SELF_INSTALL", "윈도우를 따로 사서 설치할게요"),
                new RecommendationFormPageModel.Option("MACOS", "맥북도 괜찮아요"));
        List<RecommendationFormPageModel.Option> priorities = List.of(
                new RecommendationFormPageModel.Option("BALANCED", "균형"),
                new RecommendationFormPageModel.Option("PERFORMANCE", "성능 우선"),
                new RecommendationFormPageModel.Option("PORTABILITY", "휴대성 우선"));
        return new RecommendationFormPageModel(purposes, carries, osOptions, priorities,
                List.of(80, 100, 120, 150, 200, 300));
    }

    public RecommendationResultPageModel resultPage(NeedsForm form) {
        NeedsForm effective = NeedsSanitizer.copyWithoutPrimary(form);
        List<String> errors = effective.validate();
        if (!errors.isEmpty()) {
            return new RecommendationResultPageModel(form, null, formUrl(effective),
                    null, null, null, null, null, null, null, null, null,
                    List.of(), List.of(), List.of(), null, List.of(), List.of(), errors);
        }
        BuyerNeeds needs = effective.toBuyerNeeds();
        List<LaptopOffer> offers = advice.engineOffers();
        Recommendation recommendation = advice.recommend(needs, offers);
        Pick a = recommendation.best().orElse(null);
        Pick b = recommendation.alternative().orElse(null);
        String aBadge = a == null ? null : (b != null ? "A " : "") + "가장 잘 맞는 추천";
        String bBadge = b == null ? null
                : "B " + benefitLabel(recommendation.alternativeBenefit().orElse(null));

        List<ProposalData> proposalData = new ArrayList<>();
        List<Relaxation> leftoverRelaxations = new ArrayList<>();
        if (a == null) {
            java.util.Set<Long> shownIds = new java.util.HashSet<>();
            for (Relaxation relaxation : recommendation.relaxations()) {
                if (proposalData.size() >= 2) {
                    leftoverRelaxations.add(relaxation);
                    continue;
                }
                NeedsForm changed = applyRelaxation(effective.copy(), relaxation);
                Pick adjustedA = null;
                BuyerNeeds adjustedNeeds = null;
                if (changed != null && changed.validate().isEmpty()) {
                    try {
                        adjustedNeeds = changed.toBuyerNeeds();
                        adjustedA = advice.recommend(adjustedNeeds, offers).best().orElse(null);
                    } catch (RuntimeException ex) {
                        adjustedA = null;
                    }
                }
                if (adjustedA == null || !shownIds.add(adjustedA.offer().id())) {
                    leftoverRelaxations.add(relaxation);
                    continue;
                }
                proposalData.add(new ProposalData(relaxation, changed, adjustedNeeds, adjustedA));
            }
        }

        List<Long> ids = new ArrayList<>();
        if (a != null) ids.add(a.offer().id());
        if (b != null) ids.add(b.offer().id());
        for (ProposalData data : proposalData) ids.add(data.pick().offer().id());
        Map<Long, PublicCatalogCard> cards = ids.isEmpty() ? Map.of() : catalog.cardsByIds(ids);
        RecommendationPickView aView = a == null ? null : pickView(a, cards, needs, effective);
        RecommendationPickView bView = b == null ? null : pickView(b, cards, needs, effective);
        List<RecommendationResultPageModel.RelaxationCardView> proposals = new ArrayList<>();
        for (int index = 0; index < proposalData.size(); index++) {
            ProposalData data = proposalData.get(index);
            proposals.add(new RecommendationResultPageModel.RelaxationCardView(
                    "pick-proposal-" + (index + 1),
                    index == 0 ? "A" : "B",
                    ResultShortCopy.relaxationBadge(data.relaxation()),
                    resultUrl(data.form()),
                    pickView(data.pick(), cards, data.needs(), data.form())));
        }

        RecommendationResultPageModel.DifferenceBandView band = null;
        if (a != null && b != null) {
            List<Difference> rawDifferences = b.differences().stream()
                    .filter(difference -> !"price".equals(difference.field()))
                    .toList();
            List<String> better = rawDifferences.stream()
                    .filter(difference -> difference.direction() == Difference.Direction.BETTER)
                    .map(difference -> ResultShortCopy.difference(difference, difference.text())).toList();
            List<String> worse = rawDifferences.stream()
                    .filter(difference -> difference.direction() == Difference.Direction.WORSE)
                    .map(difference -> ResultShortCopy.difference(difference, difference.text())).toList();
            List<String> neutral = rawDifferences.stream()
                    .filter(difference -> difference.direction() == Difference.Direction.NEUTRAL)
                    .map(difference -> ResultShortCopy.difference(difference, difference.text())).toList();
            long delta = b.totalCostWon() - a.totalCostWon();
            String extraCostLabel;
            if (delta > 0) {
                extraCostLabel = "B는 " + String.format(Locale.KOREA, "%,d원", delta) + " 더 내면";
            } else if (delta < 0) {
                extraCostLabel = "B는 " + String.format(Locale.KOREA, "%,d원", -delta) + " 아끼는 대신";
            } else {
                extraCostLabel = "B는 같은 가격에";
            }
            band = new RecommendationResultPageModel.DifferenceBandView(
                    extraCostLabel, better, worse, neutral,
                    differenceAdvice(needs, recommendation.alternativeBenefit().orElse(null)));
        }

        List<ExclusionReasonView> noResultReasons = a == null ? topExclusions(recommendation) : List.of();
        Integer windowsLicenseWon = advice.policy() == null ? null : advice.policy().windowsLicenseWon();
        List<RelaxationSuggestionView> relaxations = new ArrayList<>();
        for (Relaxation relaxation : leftoverRelaxations) {
            relaxations.add(relaxationView(effective, needs, windowsLicenseWon, relaxation));
        }
        RecommendationResultPageModel.CheaperTradeoffView cheaperTradeoff = recommendation.cheaperTradeoff()
                .map(relaxation -> cheaperTradeoffView(effective, relaxation, offers))
                .orElse(null);
        List<ConditionAdjustmentView> adjustments = a == null ? List.of()
                : adjustments(effective, recommendation, offers);
        if (adjustments.size() > 5) adjustments = adjustments.subList(0, 5);
        String osKey = needs.allowedOs().stream()
                .sorted(Comparator.comparingInt(Enum::ordinal))
                .map(Enum::name)
                .collect(Collectors.joining(","));
        return new RecommendationResultPageModel(
                form,
                conditionLine(needs),
                formUrl(effective),
                needs.primaryPurpose().name(),
                needs.budgetWon(),
                needs.carry().name(),
                osKey,
                aView,
                bView,
                aBadge,
                bBadge,
                band,
                noResultReasons,
                List.copyOf(relaxations),
                List.copyOf(proposals),
                cheaperTradeoff,
                adjustments,
                selectedPurposes(needs),
                List.of());
    }

    private record ProposalData(Relaxation relaxation, NeedsForm form, BuyerNeeds needs, Pick pick) {
    }

    private static String benefitLabel(BenefitKind benefit) {
        if (benefit == null) {
            return "다른 선택";
        }
        return switch (benefit) {
            case CHEAPER -> "더 저렴한 선택";
            case SERVICE -> "AS가 편한 선택";
            case LIGHTER -> "더 가벼운 선택";
            case FASTER -> "그래픽이 더 강한 선택";
            case RAM -> "RAM이 더 넉넉한 선택";
            case BATTERY -> "배터리가 더 큰 선택";
            case BIGGER_SCREEN -> "화면이 더 큰 선택";
            case BETTER_DISPLAY -> "화면이 더 좋은 선택";
        };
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

    public static String conditionLine(BuyerNeeds needs) {
        List<String> parts = new ArrayList<>();
        List<String> purposes = new ArrayList<>();
        purposes.add(Labels.needsPurpose(needs.primaryPurpose()));
        needs.secondaryPurposes().stream()
                .sorted(Comparator.comparingInt(Enum::ordinal))
                .map(Labels::needsPurpose)
                .forEach(purposes::add);
        parts.add(String.join(", ", purposes));
        parts.add(Labels.carry(needs.carry()));
        parts.add(Labels.wonShort(needs.budgetWon()));
        List<String> os = new ArrayList<>();
        if (needs.allowedOs().contains(OsChoice.WINDOWS_SELF_INSTALL)) {
            os.add("윈도우 직접 설치");
        } else if (needs.allowedOs().contains(OsChoice.WINDOWS_PREINSTALLED)) {
            os.add("윈도우");
        }
        if (needs.allowedOs().contains(OsChoice.MACOS)) {
            os.add("맥");
        }
        if (!os.isEmpty()) {
            parts.add(String.join(", ", os));
        }
        return String.join(" · ", parts);
    }

    private static String differenceAdvice(BuyerNeeds needs, BenefitKind benefit) {
        if (benefit == null) {
            return "";
        }
        return switch (benefit) {
            case CHEAPER -> "가격을 아끼려면 B, 아니면 A가 맞아요.";
            case SERVICE -> "AS가 편한 제품을 원하면 B, 아니면 A가 맞아요.";
            case LIGHTER -> weightAdvice(needs);
            case FASTER -> graphicsAdvice(needs);
            case RAM -> "넉넉한 RAM을 원하면 B, 아니면 A가 맞아요.";
            case BATTERY -> "배터리가 더 오래가면 좋으면 B, 아니면 A가 맞아요.";
            case BIGGER_SCREEN -> "화면이 더 큰 제품을 원하면 B, 아니면 A가 맞아요.";
            case BETTER_DISPLAY -> "화면이 더 좋은 제품을 원하면 B, 아니면 A가 맞아요.";
        };
    }

    private static String graphicsAdvice(BuyerNeeds needs) {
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
        return switch (graphics) {
            case LIGHT_GAME, HEAVY_GAME -> "높은 그래픽 설정으로 게임하려면 B, 아니면 A가 맞아요.";
            case VIDEO_EDIT -> "영상 편집에 더 좋은 그래픽을 원하면 B, 아니면 A가 맞아요.";
            case CAD_3D -> "CAD·3D 작업에 더 좋은 그래픽을 원하면 B, 아니면 A가 맞아요.";
            default -> "더 높은 그래픽 성능이 필요하면 B, 아니면 A가 맞아요.";
        };
    }

    private static String weightAdvice(BuyerNeeds needs) {
        if (needs.carry() == Carry.DAILY) {
            return "매일 들고 다니면 B, 주로 집이면 A가 맞아요.";
        }
        if (needs.carry() == Carry.SOMETIMES) {
            if (needs.priority() == Priority.PORTABILITY) {
                return "가볍게 들고 다니면 B, 가격을 아끼려면 A가 맞아요.";
            }
            return "자주 들고 다니면 B, 가끔이면 A가 맞아요.";
        }
        return "더 가벼운 제품을 원하면 B, 가격을 아끼려면 A가 맞아요.";
    }

    private RecommendationPickView pickView(Pick pick, Map<Long, PublicCatalogCard> cards,
                                            BuyerNeeds needs, NeedsForm detailConditions) {
        LaptopOffer offer = pick.offer();
        PublicCatalogCard card = cards.get(offer.id());
        List<PurposeFitView> fits = Arrays.stream(Purpose.values())
                .map(purpose -> PurposeFitView.of(purpose, pick.fits().getOrDefault(purpose, Fit.UNKNOWN)))
                .toList();
        String affiliateUrl = advice.eligible(offer) ? offer.affiliateUrl() : null;
        String os = LaptopDisplayTextPolicy.humanizeOs(offer.os());
        String cpu = LaptopDisplayTextPolicy.cpuLabel(offer.cpuManufacturer(), offer.cpu());
        String bodyLine = ResultShortCopy.bodyLine(offer.screenInch(), offer.weightKg(), os);
        String displayName = ResultShortCopy.displayName(
                offer.name(), offer.ramGb(), offer.storageGb(), bodyLine);
        boolean hasWindowsLicense = needs != null && needs.hasWindowsLicense();
        List<NoteView> unknowns = pick.unknowns().stream()
                .filter(unknown -> !(pick.windowsCostUnknown() && "WINDOWS_COST_UNKNOWN".equals(unknown.code())))
                .map(unknown -> new NoteView(unknown.code(), ResultShortCopy.unknownLabel(unknown)))
                .toList();
        String unknownSummary = ResultShortCopy.unknownSentence(
                unknowns.stream().map(NoteView::text).toList());
        return new RecommendationPickView(
                offer.id(),
                displayName,
                pick.totalCostWon(),
                pick.windowsCostUnknown(),
                pick.primaryFit().name(),
                fits,
                pick.reasons().stream()
                        .filter(reason -> !REDUNDANT_REASON_CODES.contains(reason.code()))
                        .limit(3)
                        .map(reason -> new NoteView(reason.code(), ResultShortCopy.reason(reason)))
                        .toList(),
                pick.cautions().stream()
                        .filter(caution -> showCaution(caution, needs))
                        .map(caution -> new NoteView(caution.code(),
                                ResultShortCopy.caution(caution, offer.ramGb(), offer.storageGb(), hasWindowsLicense)))
                        .toList(),
                affiliateUrl,
                card == null ? null : card.imageUrl(),
                cpu,
                offer.gpu(),
                offer.ramGb(),
                offer.storageGb(),
                offer.screenInch(),
                offer.weightKg(),
                os,
                card == null ? null : card.getPriceDateText(),
                detailUrl(offer.id(), detailConditions),
                unknownSummary);
    }

    private static boolean showCaution(Note caution, BuyerNeeds needs) {
        if (!"SRGB_LOW".equals(caution.code()) || needs == null) {
            return true;
        }
        if (needs.primaryPurpose() == Purpose.PHOTO_DESIGN || needs.primaryPurpose() == Purpose.VIDEO_EDIT) {
            return true;
        }
        return needs.secondaryPurposes().stream()
                .anyMatch(purpose -> purpose == Purpose.PHOTO_DESIGN || purpose == Purpose.VIDEO_EDIT);
    }

    private static String detailUrl(long id, NeedsForm conditions) {
        if (conditions == null) {
            return "/laptops/" + id;
        }
        return ConditionUrls.withConditions("/laptops/" + id, conditions);
    }

    private RelaxationSuggestionView relaxationView(
            NeedsForm original, BuyerNeeds needs, Integer windowsLicenseWon, Relaxation relaxation) {
        NeedsForm changed = applyRelaxation(original.copy(), relaxation);
        String url = changed == null ? null : resultUrl(changed);
        return new RelaxationSuggestionView(
                url,
                ResultShortCopy.relaxationLabel(relaxation),
                ResultShortCopy.relaxationAmount(relaxation, needs.hasWindowsLicense(), windowsLicenseWon));
    }

    private RecommendationResultPageModel.CheaperTradeoffView cheaperTradeoffView(
            NeedsForm original, Relaxation relaxation, List<LaptopOffer> offers) {
        NeedsForm changed = applyRelaxation(original.copy(), relaxation);
        String url = changed == null ? null : resultUrl(changed);
        String name = laptopName(relaxation.exampleLaptopId(), offers);
        String label = tradeoffSentence(relaxation, name, relaxation.exampleTotalCostWon());
        return new RecommendationResultPageModel.CheaperTradeoffView(label, url);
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
            case "maxWeightKg", "weight" -> "무게 기준을 낮추면 ";
            case "minRamGb", "ram" -> "RAM 기준을 낮추면 ";
            case "ramUpgradeable", "ramUpgrade" -> "RAM 증설 조건을 빼면 ";
            case "minStorageGb", "storage" -> "저장 공간 기준을 낮추면 ";
            case "minScreenInch", "maxScreenInch", "screenMin", "screenMax" -> "화면 크기 조건을 넓히면 ";
            default -> "선호 조건을 양보하면 ";
        };
    }

    private List<ConditionAdjustmentView> adjustments(NeedsForm form, Recommendation original,
                                                      List<LaptopOffer> offers) {
        List<ConditionAdjustmentView> views = new ArrayList<>();
        Integer budget = form.effectiveBudgetWon();
        if (budget != null && budget > 100_000) {
            NeedsForm changed = form.copy();
            changed.setBudget(String.valueOf(budget - 100_000));
            ConditionAdjustmentView view = adjustment(
                    "lower-budget", "예산을 10만원 낮추면", changed, original, offers);
            if (view != null) views.add(view);
        }
        Double requestedWeight = form.effectiveMaxWeightValue();
        Double weightBaseline = requestedWeight;
        if (weightBaseline == null) {
            Pick recommendedA = original.best().orElse(null);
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
            ConditionAdjustmentView view = adjustment(
                    "lighter", "더 가벼운 제품을 찾으면", changed, original, offers);
            if (view != null) views.add(view);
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
            ConditionAdjustmentView view = adjustment(
                    "remove-games", "게임을 하지 않으면", changed, original, offers);
            if (view != null) views.add(view);
        }
        if (!form.effectiveOsChoices().contains(OsChoice.WINDOWS_SELF_INSTALL)) {
            NeedsForm changed = form.copy();
            List<String> os = new ArrayList<>(changed.getOs());
            if (!os.contains("WINDOWS_SELF_INSTALL")) os.add("WINDOWS_SELF_INSTALL");
            changed.setOs(os);
            ConditionAdjustmentView view = adjustment(
                    "windows-self-install", "윈도우를 직접 설치하면", changed, original, offers);
            if (view != null) views.add(view);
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

    private ConditionAdjustmentView adjustment(String key, String label, NeedsForm changed,
                                               Recommendation original, List<LaptopOffer> offers) {
        Recommendation adjusted = null;
        try {
            if (changed.validate().isEmpty()) {
                adjusted = advice.recommend(changed.toBuyerNeeds(), offers);
            }
        } catch (RuntimeException ex) {
            adjusted = null;
        }
        Pick originalA = original.best().orElse(null);
        Pick adjustedA = adjusted == null ? null : adjusted.best().orElse(null);
        if (adjustedA == null || samePick(originalA, adjustedA)) {
            return null;
        }
        String url = resultUrl(changed);
        return new ConditionAdjustmentView(
                key,
                label,
                url,
                shortOfferName(adjustedA.offer()),
                adjustedA.totalCostWon());
    }

    private static String shortOfferName(LaptopOffer offer) {
        String os = LaptopDisplayTextPolicy.humanizeOs(offer.os());
        String bodyLine = ResultShortCopy.bodyLine(offer.screenInch(), offer.weightKg(), os);
        return ResultShortCopy.displayName(offer.name(), offer.ramGb(), offer.storageGb(), bodyLine);
    }

    private static boolean samePick(Pick left, Pick right) {
        if (left == null || right == null) return left == right;
        return left.offer().id() == right.offer().id() && left.totalCostWon() == right.totalCostWon();
    }

    private NeedsForm applyRelaxation(NeedsForm changed, Relaxation relaxation) {
        String value = relaxation.value();
        switch (relaxation.kind()) {
            case RAISE_BUDGET -> changed.setBudget(value);
            case ALLOW_SELF_INSTALL_AND_RAISE_BUDGET -> {
                addOs(changed, "WINDOWS_SELF_INSTALL");
                changed.setBudget(value);
            }
            case ALLOW_SELF_INSTALL -> addOs(changed, "WINDOWS_SELF_INSTALL");
            case ALLOW_MACOS -> addOs(changed, "MACOS");
            case CONDITION -> {
                if (!applyConditionRelaxation(changed, relaxation.condition(), value)) {
                    return null;
                }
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

    private static boolean applyConditionRelaxation(NeedsForm changed, Condition condition, String value) {
        if (condition == null) return false;
        return switch (condition) {
            case WEIGHT -> {
                changed.setMaxWeight(value);
                changed.setMaxWeightKg(null);
                yield true;
            }
            case RAM -> {
                changed.setMinRam(value);
                yield true;
            }
            case STORAGE -> {
                changed.setMinStorage(value);
                yield true;
            }
            case SCREEN_MIN -> {
                changed.setScreenSizes(new ArrayList<>());
                changed.setMinScreen(value);
                yield true;
            }
            case SCREEN_MAX -> {
                changed.setScreenSizes(new ArrayList<>());
                changed.setMaxScreen(value);
                yield true;
            }
            case RAM_UPGRADE -> {
                changed.setRamUpgrade("");
                removeMust(changed, "ramUpgrade");
                yield true;
            }
            default -> false;
        };
    }

    private static void waivePreferred(NeedsForm form, String value) {
        switch (value == null ? "" : value) {
            case "maxWeightKg", "weight" -> {
                form.setMaxWeight(null);
                form.setMaxWeightKg(null);
            }
            case "minRamGb", "ram" -> form.setMinRam(null);
            case "ramUpgradeable", "ramUpgrade" -> form.setRamUpgrade(null);
            case "minStorageGb", "storage" -> form.setMinStorage(null);
            case "minScreenInch", "screenMin" -> {
                Integer max = form.effectiveMaxScreen();
                form.setScreenSizes(new ArrayList<>());
                form.setMinScreen(null);
                form.setMaxScreen(max == null ? null : String.valueOf(max));
            }
            case "maxScreenInch", "screenMax" -> {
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
        NeedsForm changed = applyRelaxation(effective, relaxation);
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
