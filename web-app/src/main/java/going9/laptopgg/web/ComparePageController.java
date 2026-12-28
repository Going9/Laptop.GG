package going9.laptopgg.web;

import going9.laptopgg.advice.AdviceService;
import going9.laptopgg.advice.NeedsParseResult;
import going9.laptopgg.advice.NeedsQueryService;
import going9.laptopgg.catalog.InvalidCommandException;
import going9.laptopgg.catalog.LaptopDisplayTextPolicy;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.insight.Conditions;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.RecommendationEngine;
import going9.laptopgg.web.view.ComparePageModel;
import going9.laptopgg.web.view.ConditionUrls;
import going9.laptopgg.web.view.ComparePageModel.Standing;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@PageController
public class ComparePageController {
    private static final String MISSING = "확인되지 않았어요";

    private final AdviceService advice;
    private final PublicCatalog catalog;
    private final InsightRecorder insights;
    private final RecommendationEngine engine;
    private final NeedsQueryService queryService;

    public ComparePageController(AdviceService advice, PublicCatalog catalog, InsightRecorder insights,
                                 RecommendationEngine engine, NeedsQueryService queryService) {
        this.advice = advice;
        this.catalog = catalog;
        this.insights = insights;
        this.engine = engine;
        this.queryService = queryService;
    }

    @GetMapping("/compare")
    public String compare(@RequestParam(name = "ids", required = false) List<Long> ids,
                          Model model, HttpServletRequest request) {
        ComparePageModel page;
        Long baseId = null;
        try {
            List<LaptopOffer> offers = advice.compareByIds(ids);
            baseId = offers.get(0).id();
            List<Long> offerIds = offers.stream().map(LaptopOffer::id).toList();
            Map<Long, PublicCatalogCard> cards = catalog.cardsByIds(offerIds);
            Map<String, List<String>> conditionQuery = conditionQuery(request);
            List<ComparePageModel.CompareProductView> products = offers.stream()
                    .map(offer -> product(offer, cards.get(offer.id()), conditionQuery))
                    .toList();
            Map<String, List<Standing>> standings = CompareRatings.evaluate(offers, engine);
            page = new ComparePageModel(products, rows(offers, standings), List.of());
        } catch (InvalidCommandException ex) {
            page = new ComparePageModel(List.of(), List.of(), List.of(ex.getMessage()));
        }
        model.addAttribute("comparePage", page);
        model.addAttribute("noindex", true);
        if (baseId != null && !InsightHttp.isBot(request)) {
            try {
                insights.record(InsightEvent.COMPARE_VIEW, "compare", baseId, Conditions.none());
            } catch (RuntimeException ignored) {
                // Comparison rendering must not depend on analytics storage.
            }
        }
        return "compare";
    }

    private Map<String, List<String>> conditionQuery(HttpServletRequest request) {
        if (!queryService.hasConditionParams(request)) {
            return Map.of();
        }
        NeedsParseResult parsed = queryService.parse(request, true);
        return parsed.valid() ? queryService.toQueryParams(parsed.needs()) : Map.of();
    }

    private ComparePageModel.CompareProductView product(
            LaptopOffer offer, PublicCatalogCard card, Map<String, List<String>> conditionQuery) {
        String detailUrl = conditionQuery.isEmpty()
                ? "/laptops/" + offer.id()
                : ConditionUrls.withConditions("/laptops/" + offer.id(), conditionQuery);
        return new ComparePageModel.CompareProductView(
                offer.id(),
                displayName(offer),
                offer.priceWon(),
                card == null ? null : card.getPriceDateText(),
                card == null ? null : card.imageUrl(),
                LaptopDisplayTextPolicy.needsSeparateWindowsCost(offer.os()),
                advice.eligible(offer) ? offer.affiliateUrl() : null,
                detailUrl);
    }

    private static String displayName(LaptopOffer offer) {
        return LaptopDisplayTextPolicy.displayName(offer.name(), offer.ramGb(), offer.storageGb(),
                LaptopDisplayTextPolicy.humanizeOs(offer.os()));
    }

    private static List<ComparePageModel.CompareRow> rows(
            List<LaptopOffer> offers, Map<String, List<Standing>> standings) {
        List<ComparePageModel.CompareRow> rows = new ArrayList<>();
        List<Standing> noStanding = Collections.nCopies(offers.size(), Standing.NONE);
        addRow(rows, "가격",
                offers.stream()
                        .map(offer -> offer.priceWon() == null || offer.priceWon() <= 0
                                ? MISSING : String.format(Locale.KOREA, "%,d원", offer.priceWon()))
                        .toList(),
                offers.stream()
                        .map(offer -> LaptopDisplayTextPolicy.needsSeparateWindowsCost(offer.os())
                                ? "윈도우 직접 설치 필요" : null)
                        .toList(),
                standings.get(CompareRatings.PRICE));
        addRow(rows, "무게",
                offers.stream()
                        .map(offer -> offer.weightKg() == null ? MISSING : compact(offer.weightKg()) + "kg")
                        .toList(),
                standings.get(CompareRatings.WEIGHT));
        addRow(rows, "CPU",
                offers.stream()
                        .map(offer -> textOrMissing(
                                LaptopDisplayTextPolicy.shortCpuName(offer.cpuManufacturer(), offer.cpu())))
                        .toList(),
                standings.get(CompareRatings.CPU_TIER));
        addRow(rows, "그래픽",
                offers.stream()
                        .map(offer -> textOrMissing(LaptopDisplayTextPolicy.shortGpuName(offer.gpu())))
                        .toList(),
                standings.get(CompareRatings.GPU_TIER));
        addRow(rows, "메모리",
                offers.stream()
                        .map(offer -> offer.ramGb() == null ? MISSING : offer.ramGb() + "GB")
                        .toList(),
                standings.get(CompareRatings.RAM));
        addRow(rows, "저장 공간",
                offers.stream()
                        .map(offer -> offer.storageGb() == null ? MISSING : offer.storageGb() + "GB")
                        .toList(),
                standings.get(CompareRatings.STORAGE));
        addRow(rows, "화면",
                offers.stream()
                        .map(offer -> offer.screenInch() == null ? MISSING : offer.screenInch() + "형")
                        .toList(),
                noStanding);
        addRow(rows, "배터리",
                offers.stream()
                        .map(offer -> offer.batteryWh() == null ? MISSING : compact(offer.batteryWh()) + "Wh")
                        .toList(),
                standings.get(CompareRatings.BATTERY));
        addRow(rows, "운영체제",
                offers.stream()
                        .map(offer -> textOrMissing(LaptopDisplayTextPolicy.humanizeOs(offer.os())))
                        .toList(),
                standings.get(CompareRatings.OS));
        addRow(rows, "색역",
                offers.stream()
                        .map(offer -> textOrMissing(offer.colorGamut()))
                        .toList(),
                noStanding);
        return List.copyOf(rows);
    }

    private static void addRow(List<ComparePageModel.CompareRow> rows, String label,
                               List<String> values, List<Standing> standings) {
        addRow(rows, label, values, List.of(), standings);
    }

    private static void addRow(List<ComparePageModel.CompareRow> rows, String label,
                               List<String> values, List<String> notes, List<Standing> standings) {
        List<ComparePageModel.CompareCell> cells = new ArrayList<>();
        for (int index = 0; index < values.size(); index++) {
            String value = values.get(index);
            String note = index < notes.size() ? notes.get(index) : null;
            Standing standing = MISSING.equals(value)
                    ? Standing.NONE : standings.get(index);
            cells.add(new ComparePageModel.CompareCell(value, note, standing));
        }
        rows.add(new ComparePageModel.CompareRow(label, List.copyOf(cells)));
    }

    private static String textOrMissing(String value) {
        return value == null || value.isBlank() ? MISSING : value.trim();
    }

    private static String compact(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}
