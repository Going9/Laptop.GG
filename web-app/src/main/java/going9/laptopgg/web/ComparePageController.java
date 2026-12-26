package going9.laptopgg.web;

import going9.laptopgg.advice.AdviceService;
import going9.laptopgg.catalog.InvalidCommandException;
import going9.laptopgg.catalog.LaptopDisplayTextPolicy;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.insight.Conditions;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.recommendation.Difference;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.web.view.ComparePageModel;
import going9.laptopgg.web.view.DifferenceView;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@PageController
public class ComparePageController {
    private static final String MISSING = "확인되지 않았어요";

    private final AdviceService advice;
    private final PublicCatalog catalog;
    private final InsightRecorder insights;

    public ComparePageController(AdviceService advice, PublicCatalog catalog, InsightRecorder insights) {
        this.advice = advice;
        this.catalog = catalog;
        this.insights = insights;
    }

    @GetMapping("/compare")
    public String compare(@RequestParam(name = "ids", required = false) List<Long> ids,
                          Model model, HttpServletRequest request) {
        ComparePageModel page;
        Long baseId = null;
        try {
            AdviceService.Comparison comparison = advice.compareByIds(ids);
            List<LaptopOffer> offers = new ArrayList<>();
            offers.add(comparison.base());
            comparison.items().forEach(item -> offers.add(item.offer()));
            baseId = comparison.base().id();
            List<Long> offerIds = offers.stream().map(LaptopOffer::id).toList();
            Map<Long, PublicCatalogCard> cards = catalog.cardsByIds(offerIds);
            List<ComparePageModel.CompareProductView> products = offers.stream()
                    .map(offer -> product(offer, cards.get(offer.id())))
                    .toList();
            List<ComparePageModel.DifferenceGroup> groups = comparison.items().stream()
                    .map(item -> new ComparePageModel.DifferenceGroup(
                            item.offer().id(),
                            displayName(item.offer()),
                            item.differences().stream()
                                    .map(difference -> compareDifference(
                                            difference, comparison.base(), item.offer()))
                                    .toList()))
                    .toList();
            page = new ComparePageModel(products, groups, rows(offers), List.of());
        } catch (InvalidCommandException ex) {
            page = new ComparePageModel(List.of(), List.of(), List.of(), List.of(ex.getMessage()));
        }
        model.addAttribute("comparePage", page);
        model.addAttribute("comparison", page);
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

    private ComparePageModel.CompareProductView product(LaptopOffer offer, PublicCatalogCard card) {
        return new ComparePageModel.CompareProductView(
                offer.id(),
                displayName(offer),
                offer.modelFamily(),
                offer.priceWon(),
                card == null ? null : card.getPriceDateText(),
                card == null ? null : card.imageUrl(),
                LaptopDisplayTextPolicy.cpuLabel(offer.cpuManufacturer(), offer.cpu()),
                offer.gpu(),
                offer.ramGb(),
                offer.storageGb(),
                offer.screenInch(),
                offer.weightKg(),
                offer.batteryWh(),
                LaptopDisplayTextPolicy.humanizeOs(offer.os()),
                LaptopDisplayTextPolicy.needsSeparateWindowsCost(offer.os()),
                offer.colorGamut(),
                advice.eligible(offer) ? offer.affiliateUrl() : null,
                "/laptops/" + offer.id());
    }

    private static String displayName(LaptopOffer offer) {
        return LaptopDisplayTextPolicy.displayName(offer.name(), offer.ramGb(), offer.storageGb(),
                LaptopDisplayTextPolicy.humanizeOs(offer.os()));
    }

    private static DifferenceView compareDifference(Difference difference, LaptopOffer base, LaptopOffer other) {
        DifferenceView view = DifferenceView.from(difference, base, other);
        if ("price".equals(difference.field()) && view.text() != null && view.text().startsWith("가격이 ")) {
            return new DifferenceView(view.field(), view.baseValue(), view.otherValue(),
                    view.direction(), view.directionLabel(),
                    "판매가가 " + view.text().substring("가격이 ".length()));
        }
        return view;
    }

    private static List<ComparePageModel.CompareRow> rows(List<LaptopOffer> offers) {
        List<ComparePageModel.CompareRow> rows = new ArrayList<>();
        addRow(rows, "가격", offers.stream()
                .map(offer -> offer.priceWon() == null || offer.priceWon() <= 0
                        ? MISSING : String.format(Locale.KOREA, "%,d원", offer.priceWon()))
                .toList(), offers.stream()
                .map(offer -> LaptopDisplayTextPolicy.needsSeparateWindowsCost(offer.os())
                        ? "윈도우 구입비 별도" : null)
                .toList());
        addRow(rows, "무게", offers.stream()
                .map(offer -> offer.weightKg() == null ? MISSING : compact(offer.weightKg()) + "kg")
                .toList());
        addRow(rows, "CPU", offers.stream()
                .map(offer -> {
                    String cpu = LaptopDisplayTextPolicy.cpuLabel(offer.cpuManufacturer(), offer.cpu());
                    return hasText(cpu) ? cpu : MISSING;
                })
                .toList());
        addRow(rows, "GPU", offers.stream()
                .map(offer -> hasText(offer.gpu()) ? offer.gpu() : MISSING)
                .toList());
        addRow(rows, "메모리", offers.stream()
                .map(offer -> offer.ramGb() == null ? MISSING : offer.ramGb() + "GB")
                .toList());
        addRow(rows, "저장 공간", offers.stream()
                .map(offer -> offer.storageGb() == null ? MISSING : offer.storageGb() + "GB")
                .toList());
        addRow(rows, "화면 크기", offers.stream()
                .map(offer -> offer.screenInch() == null ? MISSING : offer.screenInch() + "형")
                .toList());
        addRow(rows, "배터리", offers.stream()
                .map(offer -> offer.batteryWh() == null ? MISSING : compact(offer.batteryWh()) + "Wh")
                .toList());
        addRow(rows, "운영체제", offers.stream()
                .map(offer -> {
                    String os = LaptopDisplayTextPolicy.humanizeOs(offer.os());
                    return hasText(os) ? os : MISSING;
                })
                .toList());
        addRow(rows, "색역", offers.stream()
                .map(offer -> hasText(offer.colorGamut()) ? offer.colorGamut() : MISSING)
                .toList());
        return List.copyOf(rows);
    }

    private static void addRow(List<ComparePageModel.CompareRow> rows, String label, List<String> values) {
        addRow(rows, label, values, List.of());
    }

    private static void addRow(List<ComparePageModel.CompareRow> rows, String label, List<String> values,
                               List<String> notes) {
        String base = values.isEmpty() ? MISSING : values.get(0);
        List<ComparePageModel.CompareCell> cells = new ArrayList<>();
        boolean anyDifferent = false;
        for (int index = 0; index < values.size(); index++) {
            String value = values.get(index);
            boolean different = !value.equals(base);
            if (different) {
                anyDifferent = true;
            }
            String note = index < notes.size() ? notes.get(index) : null;
            cells.add(new ComparePageModel.CompareCell(value, different, note));
        }
        rows.add(new ComparePageModel.CompareRow(label, List.copyOf(cells), anyDifferent));
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String compact(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}
