package going9.laptopgg.web.view;

import going9.laptopgg.advice.AdviceService;
import going9.laptopgg.advice.NeedsQueryService;
import going9.laptopgg.advice.RecommendationNeeds;
import going9.laptopgg.advice.TemplateNeedsAdapter;
import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.ai.NeedsTemplateCatalog.Category;
import going9.laptopgg.ai.NeedsTemplateCatalog.Field;
import going9.laptopgg.ai.NeedsTemplateCatalog.FieldType;
import going9.laptopgg.ai.NeedsTemplateCatalog.Option;
import going9.laptopgg.ai.NeedsTemplateMerger;
import going9.laptopgg.ai.NeedsTemplateNumbers;
import going9.laptopgg.ai.NeedsTemplateResult;
import going9.laptopgg.ai.NeedsTemplateResult.FieldValue;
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
import going9.laptopgg.recommendation.Manufacturer;
import going9.laptopgg.recommendation.Note;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Pick;
import going9.laptopgg.recommendation.Priority;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.recommendation.Recommendation;
import going9.laptopgg.recommendation.Relaxation;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class RecommendationPageModelFactory {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final Set<String> REDUNDANT_REASON_CODES =
            Set.of("PRIMARY_FIT_OK", "SECONDARY_FIT_OK", "OS_INCLUDED");
    private static final List<String> CARRY_GROUP = List.of("weight", "battery", "usbC");
    private static final List<String> PERFORMANCE_GROUP =
            List.of("ram", "storage", "cpuTier", "gpuTier", "ramUpgrade");
    private static final List<String> SCREEN_GROUP =
            List.of("screenMin", "screenMax", "resolution", "brightness", "refreshRate", "color");
    private static final List<String> MAKER_GROUP = List.of("asTier", "brandInclude", "brandExclude");

    private final AdviceService advice;
    private final PublicCatalog catalog;
    private final NeedsTemplateCatalog templateCatalog;
    private final NeedsQueryService queryService;
    private final TemplateNeedsAdapter adapter;

    public RecommendationPageModelFactory(AdviceService advice, PublicCatalog catalog,
                                          NeedsTemplateCatalog templateCatalog,
                                          NeedsQueryService queryService,
                                          TemplateNeedsAdapter adapter) {
        this.advice = advice;
        this.catalog = catalog;
        this.templateCatalog = templateCatalog;
        this.queryService = queryService;
        this.adapter = adapter;
    }

    public RecommendationFormPageModel formPage(RecommendationNeeds needs) {
        RecommendationNeeds effective = needs == null ? RecommendationNeeds.empty() : needs;
        NeedsTemplateResult completed = effective.completedTemplate(templateCatalog);
        List<RecommendationFormPageModel.Option> categories = templateCatalog.categories().stream()
                .map(category -> new RecommendationFormPageModel.Option(category.id(), category.name()))
                .toList();
        RecommendationFormPageModel.FieldView carry = fieldView(
                templateCatalog.field("carry"), completed.fields().get("carry"));
        RecommendationFormPageModel.FieldView os = fieldView(
                templateCatalog.field("os"), completed.fields().get("os"));
        RecommendationFormPageModel.FieldView priority = fieldView(
                templateCatalog.field("priority"), completed.fields().get("priority"));
        RecommendationFormPageModel.FieldView license = fieldView(
                templateCatalog.field("license"), completed.fields().get("license"));
        RecommendationFormPageModel.FieldView charger = fieldView(
                templateCatalog.field("charger"), completed.fields().get("charger"));
        List<RecommendationFormPageModel.FieldGroup> groups = List.of(
                new RecommendationFormPageModel.FieldGroup("휴대",
                        groupFields(CARRY_GROUP, completed)),
                new RecommendationFormPageModel.FieldGroup("성능",
                        groupFields(PERFORMANCE_GROUP, completed)),
                new RecommendationFormPageModel.FieldGroup("화면",
                        groupFields(SCREEN_GROUP, completed)),
                new RecommendationFormPageModel.FieldGroup("제조사",
                        groupFields(MAKER_GROUP, completed)));
        String templatesJson = categoryTemplatesJson(effective.also());
        return new RecommendationFormPageModel(
                categories, carry, os, priority, license, charger, groups, templatesJson);
    }

    private List<RecommendationFormPageModel.FieldView> groupFields(
            List<String> keys, NeedsTemplateResult completed) {
        List<RecommendationFormPageModel.FieldView> result = new ArrayList<>();
        for (String key : keys) {
            Field field = templateCatalog.field(key);
            if (field != null) {
                result.add(fieldView(field, completed.fields().get(key)));
            }
        }
        return List.copyOf(result);
    }

    private RecommendationFormPageModel.FieldView fieldView(Field field, FieldValue value) {
        List<RecommendationFormPageModel.Option> options = new ArrayList<>(field.options().stream()
                .map(option -> new RecommendationFormPageModel.Option(option.value(), option.label()))
                .toList());
        boolean multi = field.type() == FieldType.ENUM_LIST;
        boolean singleLevel = field.type() == FieldType.ENUM || field.type() == FieldType.ENUM_LIST;
        List<String> selected = List.of();
        if (multi) {
            Object raw = value == null ? null : (value.must() != null ? value.must() : value.want());
            if (raw instanceof List<?> list) {
                selected = list.stream().map(String::valueOf).toList();
            }
            for (String item : selected) {
                addMissingOption(options, field, item);
            }
        } else if (field.type() != FieldType.ENUM) {
            if (value != null) {
                if (value.must() != null) {
                    addMissingOption(options, field, NeedsTemplateNumbers.format(value.must()));
                }
                if (value.want() != null) {
                    addMissingOption(options, field, NeedsTemplateNumbers.format(value.want()));
                }
            }
        }
        return new RecommendationFormPageModel.FieldView(
                field.key(),
                field.label(),
                field.type().name(),
                multi,
                singleLevel,
                field.type() == FieldType.BOOLEAN,
                "brandInclude".equals(field.key()) || "brandExclude".equals(field.key()),
                List.copyOf(options),
                value == null ? "" : NeedsTemplateNumbers.format(value.must()),
                value == null ? "" : NeedsTemplateNumbers.format(value.want()),
                selected,
                "must_" + field.key(),
                "want_" + field.key());
    }

    private static void addMissingOption(
            List<RecommendationFormPageModel.Option> options, Field field, String value) {
        for (RecommendationFormPageModel.Option option : options) {
            if (option.value().equals(value)) {
                return;
            }
        }
        String label;
        if (field.type() == FieldType.BOOLEAN) {
            label = "true".equalsIgnoreCase(value) ? "필요해요" : "필요 없어요";
        } else if (field.type() == FieldType.MIN || field.type() == FieldType.MAX) {
            String unit = field.unit() == null ? "" : field.unit();
            label = value + unit + ("MIN".equals(field.type().name()) ? " 이상" : " 이하");
        } else {
            label = field.label() + " " + value;
        }
        options.add(new RecommendationFormPageModel.Option(value, label));
    }

    private String categoryTemplatesJson(List<String> also) {
        Map<String, Object> all = new LinkedHashMap<>();
        for (Category category : templateCatalog.categories()) {
            NeedsTemplateResult result = NeedsTemplateMerger.merge(
                    templateCatalog, category.id(), also, List.of());
            Map<String, Object> fields = new LinkedHashMap<>();
            for (Field field : templateCatalog.fields()) {
                FieldValue value = result.fields().get(field.key());
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("must", value == null ? null : value.must());
                entry.put("want", value == null ? null : value.want());
                fields.put(field.key(), entry);
            }
            all.put(category.id(), fields);
        }
        return MAPPER.writeValueAsString(all);
    }

    public RecommendationResultPageModel resultPage(
            RecommendationNeeds input, List<String> inputErrors, List<String> unmatched) {
        RecommendationNeeds effective = input == null ? RecommendationNeeds.empty() : input;
        List<String> errors = inputErrors == null ? List.of() : List.copyOf(inputErrors);
        if (!errors.isEmpty()) {
            return new RecommendationResultPageModel(
                    effective, null, formUrl(effective), List.of(), List.of(), 0,
                    unmatchedMessage(unmatched), null, effective.budgetWon(), null, null,
                    null, null, null, null, null, List.of(), List.of(), List.of(), null, List.of(),
                    List.of(), errors);
        }
        BuyerNeeds needs;
        try {
            needs = adapter.toBuyerNeeds(effective);
        } catch (RuntimeException ex) {
            List<String> adapterErrors = ex instanceof going9.laptopgg.advice.NeedsValidationException validation
                    ? validation.errors() : List.of("조건을 확인해 주세요.");
            return new RecommendationResultPageModel(
                    effective, null, formUrl(effective), List.of(), List.of(), 0,
                    unmatchedMessage(unmatched), null, effective.budgetWon(), null, null,
                    null, null, null, null, null, List.of(), List.of(), List.of(), null, List.of(),
                    List.of(), adapterErrors);
        }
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
                RecommendationNeeds changed = applyRelaxation(effective, relaxation);
                Pick adjustedA = null;
                BuyerNeeds adjustedNeeds = null;
                if (changed != null) {
                    try {
                        adjustedNeeds = adapter.toBuyerNeeds(changed);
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
        ConditionViews conditionViews = conditionViews(effective);
        return new RecommendationResultPageModel(
                effective,
                conditionLine(needs),
                formUrl(effective),
                conditionViews.top(),
                conditionViews.base(),
                conditionViews.base().size(),
                unmatchedMessage(unmatched),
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

    private record ProposalData(Relaxation relaxation, RecommendationNeeds form, BuyerNeeds needs, Pick pick) {
    }

    private record ConditionViews(List<ConditionChipView> top, List<ConditionChipView> base) {
    }

    private record ConditionEntry(Field field, Object value, String level, boolean user, String editUrl) {
    }

    public List<ConditionChipView> conditionChips(RecommendationNeeds needs) {
        return conditionViews(needs).top();
    }

    private ConditionViews conditionViews(RecommendationNeeds needs) {
        NeedsTemplateResult completed = needs.completedTemplate(templateCatalog);
        String editBase = formUrl(needs);
        List<ConditionChipView> top = new ArrayList<>();
        List<ConditionChipView> folded = new ArrayList<>();
        Category category = needs.category() == null ? null : templateCatalog.category(needs.category());
        if (category != null) {
            top.add(new ConditionChipView("category", category.name(), null,
                    editBase + "#field-category", null, true, false));
        }
        for (String alsoId : needs.also()) {
            Category extra = templateCatalog.category(alsoId);
            if (extra != null) {
                top.add(new ConditionChipView("also-" + alsoId, extra.name(), null,
                        editBase + "#field-category", null, true, false));
            }
        }
        if (needs.budgetWon() != null) {
            top.add(new ConditionChipView("budget", Labels.wonShort(needs.budgetWon()) + " 이하", null,
                    editBase + "#field-budget", null, false, false));
        }
        Set<String> explicitFields = new LinkedHashSet<>();
        Map<String, Set<String>> explicitLevels = new LinkedHashMap<>();
        for (NeedsTemplateMerger.Change change : needs.changes()) {
            if (change == null || change.field() == null || templateCatalog.field(change.field()) == null) {
                continue;
            }
            explicitFields.add(change.field());
            if (change.value() != null && !NeedsTemplateMerger.Change.OFF.equals(change.level())) {
                explicitLevels.computeIfAbsent(change.field(), ignored -> new LinkedHashSet<>())
                        .add(change.level());
            }
        }
        List<ConditionEntry> entries = new ArrayList<>();
        for (Field field : templateCatalog.fields()) {
            FieldValue after = completed.fields().get(field.key());
            if (after == null) {
                continue;
            }
            String editUrl = editBase + "#field-" + field.key();
            boolean explicit = explicitFields.contains(field.key());
            if (field.type() == FieldType.ENUM || field.type() == FieldType.ENUM_LIST) {
                Object value = after.must() != null ? after.must() : after.want();
                if (value == null) {
                    continue;
                }
                String level = after.must() != null
                        ? NeedsTemplateMerger.Change.MUST : NeedsTemplateMerger.Change.WANT;
                entries.add(new ConditionEntry(field, value, level, explicit, editUrl));
                continue;
            }
            Set<String> touched = explicitLevels.getOrDefault(field.key(), Set.of());
            if (after.must() != null) {
                entries.add(new ConditionEntry(field, after.must(), NeedsTemplateMerger.Change.MUST,
                        touched.contains(NeedsTemplateMerger.Change.MUST), editUrl));
            }
            if (after.want() != null) {
                entries.add(new ConditionEntry(field, after.want(), NeedsTemplateMerger.Change.WANT,
                        touched.contains(NeedsTemplateMerger.Change.WANT), editUrl));
            }
        }
        Set<String> consumed = new HashSet<>();
        for (int index = 0; index < entries.size(); index++) {
            ConditionEntry entry = entries.get(index);
            if ("screenMin".equals(entry.field().key()) || "screenMax".equals(entry.field().key())) {
                ConditionEntry min = findEntry(entries, "screenMin", entry.level());
                ConditionEntry max = findEntry(entries, "screenMax", entry.level());
                String pairKey = entry.level();
                if (min != null && max != null && !consumed.contains(pairKey)) {
                    consumed.add(pairKey);
                    boolean user = min.user() || max.user();
                    String removeUrl = user
                            ? resultUrl(needs.withChangesForField("screenMin", List.of())
                            .withChangesForField("screenMax", List.of()))
                            : null;
                    String minText = NeedsTemplateNumbers.format(min.value());
                    String maxText = NeedsTemplateNumbers.format(max.value());
                    String range = minText.equals(maxText)
                            ? "화면 " + minText + "형"
                            : "화면 " + minText + "~" + maxText + "형";
                    ConditionChipView chip = new ConditionChipView("screenRange", range,
                            levelLabel(entry.level()), editBase + "#field-screenMin", removeUrl,
                            false, !user);
                    (user ? top : folded).add(chip);
                    continue;
                }
                if (consumed.contains(pairKey)) {
                    continue;
                }
            }
            String removeUrl = entry.user()
                    ? resultUrl(needs.withChangesForField(entry.field().key(), List.of()))
                    : null;
            ConditionChipView chip = chip(entry.field(), entry.value(), entry.level(),
                    entry.editUrl(), removeUrl, !entry.user());
            (entry.user() ? top : folded).add(chip);
        }
        return new ConditionViews(List.copyOf(top), List.copyOf(folded));
    }

    private static ConditionEntry findEntry(List<ConditionEntry> entries, String fieldKey, String level) {
        for (ConditionEntry entry : entries) {
            if (fieldKey.equals(entry.field().key()) && level.equals(entry.level())) {
                return entry;
            }
        }
        return null;
    }

    private static String levelLabel(String level) {
        return NeedsTemplateMerger.Change.MUST.equals(level) ? "꼭" : "되도록";
    }

    private ConditionChipView chip(
            Field field, Object value, String level, String editUrl, String removeUrl, boolean base) {
        String label;
        if (field.type() == FieldType.ENUM_LIST && value instanceof List<?> list) {
            List<String> parts = new ArrayList<>();
            for (Object item : list) {
                parts.add(optionCondition(field, item));
            }
            label = String.join(", ", parts);
        } else {
            label = optionCondition(field, value);
        }
        String levelLabel = null;
        if (field.type() != FieldType.ENUM && field.type() != FieldType.ENUM_LIST) {
            levelLabel = levelLabel(level);
        }
        return new ConditionChipView(field.key(), label, levelLabel, editUrl, removeUrl, false, base);
    }

    private String optionCondition(Field field, Object value) {
        String formatted = NeedsTemplateNumbers.format(value);
        Option option = field.option(formatted);
        if (option != null) {
            return option.condition();
        }
        if (field.type() == FieldType.BOOLEAN) {
            boolean bool = Boolean.parseBoolean(formatted);
            return field.label() + (bool ? "" : " 안 함");
        }
        String unit = field.unit() == null ? "" : field.unit();
        if (field.type() == FieldType.MIN) {
            return field.label() + " " + formatted + unit + " 이상";
        }
        if (field.type() == FieldType.MAX) {
            return field.label() + " " + formatted + unit + " 이하";
        }
        return field.label() + " " + formatted + unit;
    }

    private static String unmatchedMessage(List<String> unmatched) {
        if (unmatched == null || unmatched.isEmpty()) {
            return null;
        }
        String joined = unmatched.stream()
                .map(value -> "「" + value + "」")
                .collect(Collectors.joining(", "));
        return joined + "는 아직 반영하지 못했어요.";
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
                                            BuyerNeeds needs, RecommendationNeeds detailConditions) {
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
                        .map(caution -> new NoteView(caution.code(), ResultShortCopy.caution(
                                caution, offer.ramGb(), Boolean.TRUE.equals(offer.ramUpgradeable()),
                                offer.storageGb(), hasWindowsLicense)))
                        .toList(),
                affiliateUrl,
                card == null ? null : card.imageUrl(),
                cpu,
                offer.gpu(),
                offer.ramGb(),
                Boolean.TRUE.equals(offer.ramUpgradeable()),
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

    private String detailUrl(long id, RecommendationNeeds conditions) {
        if (conditions == null) {
            return "/laptops/" + id;
        }
        return ConditionUrls.withConditions("/laptops/" + id, queryService.toQueryParams(conditions));
    }

    private RelaxationSuggestionView relaxationView(
            RecommendationNeeds original, BuyerNeeds needs, Integer windowsLicenseWon, Relaxation relaxation) {
        RecommendationNeeds changed = applyRelaxation(original, relaxation);
        String url = changed == null ? null : resultUrl(changed);
        return new RelaxationSuggestionView(
                url,
                ResultShortCopy.relaxationLabel(relaxation),
                ResultShortCopy.relaxationAmount(relaxation, needs.hasWindowsLicense(), windowsLicenseWon));
    }

    private RecommendationResultPageModel.CheaperTradeoffView cheaperTradeoffView(
            RecommendationNeeds original, Relaxation relaxation, List<LaptopOffer> offers) {
        RecommendationNeeds changed = applyRelaxation(original, relaxation);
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

    private List<ConditionAdjustmentView> adjustments(RecommendationNeeds form, Recommendation original,
                                                      List<LaptopOffer> offers) {
        List<ConditionAdjustmentView> views = new ArrayList<>();
        Integer budget = form.budgetWon();
        if (budget != null && budget > 100_000) {
            RecommendationNeeds changed = form.withBudget(budget - 100_000);
            ConditionAdjustmentView view = adjustment(
                    "lower-budget", "예산을 10만원 낮추면", changed, original, offers);
            if (view != null) views.add(view);
        }
        NeedsTemplateResult completed = form.completedTemplate(templateCatalog);
        Double requestedWeight = maxWeight(completed.fields().get("weight"));
        Double weightBaseline = requestedWeight;
        if (weightBaseline == null) {
            weightBaseline = List.of(original.best(), original.alternative()).stream()
                    .flatMap(java.util.Optional::stream)
                    .map(pick -> pick.offer().weightKg())
                    .filter(Objects::nonNull)
                    .min(Double::compareTo)
                    .orElse(null);
        }
        if (weightBaseline != null) {
            double next = Math.max(0.8, Math.round((weightBaseline - 0.2) * 100.0) / 100.0);
            RecommendationNeeds changed = setFieldChange(form, "weight", NeedsTemplateMerger.Change.MUST,
                    roundWeight(next));
            ConditionAdjustmentView view = adjustment(
                    "lighter", "더 가벼운 제품을 찾으면", changed, original, offers);
            if (view != null) views.add(view);
        }
        if (hasGameCategory(form)) {
            RecommendationNeeds changed = removeGames(form);
            ConditionAdjustmentView view = adjustment(
                    "remove-games", "게임을 하지 않으면", changed, original, offers);
            if (view != null) views.add(view);
        }
        if (!currentOs(form).contains(OsChoice.WINDOWS_SELF_INSTALL.name())) {
            RecommendationNeeds changed = addOs(form, "WINDOWS_SELF_INSTALL");
            ConditionAdjustmentView view = adjustment(
                    "windows-self-install", "윈도우를 직접 설치하면", changed, original, offers);
            if (view != null) views.add(view);
        }
        return List.copyOf(views);
    }

    private static Double maxWeight(FieldValue value) {
        if (value == null) {
            return null;
        }
        Object raw = value.must() != null ? value.must() : value.want();
        return raw instanceof Number number ? number.doubleValue() : null;
    }

    private boolean hasGameCategory(RecommendationNeeds needs) {
        if (needs.category() != null) {
            Category category = templateCatalog.category(needs.category());
            if (category != null && isGamePurpose(category.extras().get("purpose"))) {
                return true;
            }
        }
        for (String alsoId : needs.also()) {
            Category category = templateCatalog.category(alsoId);
            if (category != null && isGamePurpose(category.extras().get("purpose"))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isGamePurpose(Object purpose) {
        return "LIGHT_GAME".equals(String.valueOf(purpose)) || "HEAVY_GAME".equals(String.valueOf(purpose));
    }

    private RecommendationNeeds removeGames(RecommendationNeeds needs) {
        Category primary = needs.category() == null ? null : templateCatalog.category(needs.category());
        List<String> also = new ArrayList<>();
        for (String alsoId : needs.also()) {
            Category category = templateCatalog.category(alsoId);
            if (category != null && !isGamePurpose(category.extras().get("purpose"))) {
                also.add(alsoId);
            }
        }
        if (primary != null && isGamePurpose(primary.extras().get("purpose"))) {
            return new RecommendationNeeds("OFFICE", also, needs.budgetWon(), needs.changes());
        }
        return needs.withAlso(also);
    }

    private ConditionAdjustmentView adjustment(String key, String label, RecommendationNeeds changed,
                                               Recommendation original, List<LaptopOffer> offers) {
        Recommendation adjusted = null;
        try {
            adjusted = advice.recommend(adapter.toBuyerNeeds(changed), offers);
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

    private RecommendationNeeds applyRelaxation(RecommendationNeeds changed, Relaxation relaxation) {
        String value = relaxation.value();
        return switch (relaxation.kind()) {
            case RAISE_BUDGET -> parseBudget(value) == null ? null : changed.withBudget(parseBudget(value));
            case ALLOW_SELF_INSTALL_AND_RAISE_BUDGET -> {
                Integer budget = parseBudget(value);
                yield budget == null ? null : addOs(changed, "WINDOWS_SELF_INSTALL").withBudget(budget);
            }
            case ALLOW_SELF_INSTALL -> addOs(changed, "WINDOWS_SELF_INSTALL");
            case ALLOW_MACOS -> addOs(changed, "MACOS");
            case CONDITION -> applyConditionRelaxation(changed, relaxation.condition(), value);
            case HEAVIER -> setFieldChange(changed, "carry", NeedsTemplateMerger.Change.MUST, "HOME");
            case SECONDARY_PURPOSE -> removeSecondaryPurpose(changed, value);
            case PREFERRED_CONDITION -> waivePreferred(changed, value);
        };
    }

    private RecommendationNeeds applyConditionRelaxation(
            RecommendationNeeds changed, Condition condition, String rawValue) {
        if (condition == null) {
            return null;
        }
        String fieldKey = condition.key();
        Field field = templateCatalog.field(fieldKey);
        if (field == null) {
            return null;
        }
        if (rawValue == null || rawValue.isBlank()) {
            return changed.withChangesForField(fieldKey,
                    List.of(new NeedsTemplateMerger.Change(fieldKey, NeedsTemplateMerger.Change.OFF, null)));
        }
        Object parsed;
        try {
            if (field.type() == FieldType.ENUM_LIST) {
                List<String> values = new ArrayList<>();
                for (String piece : rawValue.split(",")) {
                    String item = piece.trim();
                    if (!item.isEmpty()) {
                        Manufacturer.fromText(item).ifPresent(manufacturer -> values.add(manufacturer.name()));
                    }
                }
                if (values.isEmpty()) {
                    return changed.withChangesForField(fieldKey,
                            List.of(new NeedsTemplateMerger.Change(
                                    fieldKey, NeedsTemplateMerger.Change.OFF, null)));
                }
                parsed = List.copyOf(values);
            } else {
                parsed = templateCatalog.parseValue(fieldKey, rawValue);
            }
        } catch (IllegalArgumentException ex) {
            return null;
        }
        return setFieldChange(changed, fieldKey, NeedsTemplateMerger.Change.MUST, parsed);
    }

    private RecommendationNeeds setFieldChange(
            RecommendationNeeds needs, String fieldKey, String level, Object value) {
        return needs.withChangesForField(fieldKey,
                List.of(new NeedsTemplateMerger.Change(fieldKey, level, value)));
    }

    private RecommendationNeeds removeSecondaryPurpose(RecommendationNeeds needs, String value) {
        Purpose target = parsePurpose(value);
        List<String> also = new ArrayList<>();
        for (String alsoId : needs.also()) {
            Category category = templateCatalog.category(alsoId);
            Purpose purpose = category == null ? null : parsePurpose(String.valueOf(category.extras().get("purpose")));
            if (purpose != target && !alsoId.equals(value)) {
                also.add(alsoId);
            }
        }
        return needs.withAlso(also);
    }

    private RecommendationNeeds waivePreferred(RecommendationNeeds needs, String value) {
        String raw = value == null ? "" : value;
        String fieldKey = switch (raw) {
            case "maxWeightKg" -> "weight";
            case "minRamGb" -> "ram";
            case "ramUpgradeable" -> "ramUpgrade";
            case "minStorageGb" -> "storage";
            case "minScreenInch" -> "screenMin";
            case "maxScreenInch" -> "screenMax";
            default -> templateCatalog.field(raw) != null && Condition.fromKey(raw).isPresent() ? raw : null;
        };
        if (fieldKey == null) {
            return needs;
        }
        List<NeedsTemplateMerger.Change> changes = new ArrayList<>(needs.changes());
        changes.removeIf(change -> fieldKey.equals(change.field())
                && NeedsTemplateMerger.Change.WANT.equals(change.level()));
        changes.add(new NeedsTemplateMerger.Change(fieldKey, NeedsTemplateMerger.Change.WANT, null));
        return needs.withChanges(changes);
    }

    private RecommendationNeeds addOs(RecommendationNeeds needs, String value) {
        List<String> values = new ArrayList<>(currentOs(needs));
        if (!values.contains(value)) {
            values.add(value);
        }
        return setFieldChange(needs, "os", NeedsTemplateMerger.Change.MUST, List.copyOf(values));
    }

    private List<String> currentOs(RecommendationNeeds needs) {
        FieldValue value = needs.completedTemplate(templateCatalog).fields().get("os");
        Object raw = value == null ? null : (value.must() != null ? value.must() : value.want());
        if (raw instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }

    private static Integer asInteger(FieldValue value) {
        if (value == null) {
            return null;
        }
        Object raw = value.must() != null ? value.must() : value.want();
        return raw instanceof Number number ? (int) Math.floor(number.doubleValue()) : null;
    }

    private static Purpose parsePurpose(String value) {
        if (value == null) return null;
        try {
            return Purpose.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static Integer parseBudget(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(raw.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Object roundWeight(double value) {
        double rounded = Math.round(value * 100.0) / 100.0;
        return rounded == Math.rint(rounded) ? (Object) Long.valueOf((long) rounded) : (Object) rounded;
    }

    public String resultUrl(RecommendationNeeds needs) {
        Map<String, List<String>> params = queryService.toQueryParams(needs);
        return ConditionUrls.withConditions("/recommends/result", params);
    }

    public String formUrl(RecommendationNeeds needs) {
        Map<String, List<String>> params = queryService.toQueryParams(needs);
        if (params.isEmpty()) return "/recommends";
        return ConditionUrls.withConditions("/recommends", params);
    }

    public String relaxationResultUrl(RecommendationNeeds original, Relaxation relaxation) {
        RecommendationNeeds changed = applyRelaxation(original, relaxation);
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
