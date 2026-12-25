package going9.laptopgg.web;

import going9.laptopgg.ai.AiUsageReport;
import going9.laptopgg.catalog.LaptopQualityReport;
import going9.laptopgg.catalog.LaptopQualityService;
import going9.laptopgg.insight.DemandAnalyzer;
import going9.laptopgg.insight.DemandReport;
import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.web.view.Labels;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.LinkedHashMap;
import java.util.Map;

@PageController
public class AdminOverviewPageController {
    private static final Map<String, String> QUALITY_LABELS = qualityLabels();

    private final LaptopQualityService quality;
    private final DemandAnalyzer demand;
    private final AiUsageReport aiUsage;

    public AdminOverviewPageController(LaptopQualityService quality, DemandAnalyzer demand,
                                       AiUsageReport aiUsage) {
        this.quality = quality;
        this.demand = demand;
        this.aiUsage = aiUsage;
    }

    @GetMapping("/admin")
    public String adminHome() {
        return "redirect:/admin/laptops";
    }

    @GetMapping("/admin/quality")
    public String quality(Model model) {
        LaptopQualityReport report = quality.report();
        model.addAttribute("report", report);
        model.addAttribute("qualityLabels", QUALITY_LABELS);
        model.addAttribute("adminSection", "quality");
        model.addAttribute("noindex", true);
        return "admin/quality";
    }

    @GetMapping("/admin/demand")
    public String demand(@RequestParam(defaultValue = "14") int days,
                         Model model,
                         HttpServletResponse response) {
        model.addAttribute("adminSection", "demand");
        model.addAttribute("noindex", true);
        model.addAttribute("days", days);
        model.addAttribute("purposeLabels", purposeLabels());
        model.addAttribute("carryLabels", carryLabels());
        if (days < DemandAnalyzer.MIN_DAYS || days > DemandAnalyzer.MAX_DAYS) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            model.addAttribute("error", "기간은 1일에서 180일 사이로 골라 주세요.");
            model.addAttribute("report", null);
            return "admin/demand";
        }
        DemandReport report = demand.report(days);
        model.addAttribute("report", report);
        return "admin/demand";
    }

    @GetMapping("/admin/ai-usage")
    public String aiUsage(Model model) {
        AiUsageReport.Summary summary = aiUsage.summary();
        model.addAttribute("summary", summary);
        model.addAttribute("monthRange", summary.monthStart() + " ~ " + summary.monthEnd());
        model.addAttribute("todayCostUsd", summary.todayCostMicroUsd() / 1_000_000.0);
        model.addAttribute("monthCostUsd", summary.monthCostMicroUsd() / 1_000_000.0);
        model.addAttribute("adminSection", "ai-usage");
        model.addAttribute("noindex", true);
        return "admin/ai-usage";
    }

    private static Map<String, String> purposeLabels() {
        Map<String, String> labels = new LinkedHashMap<>();
        for (Purpose purpose : Purpose.values()) {
            labels.put(purpose.name(), Labels.purpose(purpose));
        }
        return Map.copyOf(labels);
    }

    private static Map<String, String> carryLabels() {
        Map<String, String> labels = new LinkedHashMap<>();
        for (Carry carry : Carry.values()) {
            labels.put(carry.name(), Labels.carry(carry));
        }
        return Map.copyOf(labels);
    }

    private static Map<String, String> qualityLabels() {
        Map<String, String> labels = new LinkedHashMap<>();
        labels.put(LaptopQualityService.SPEC_ISSUE, "사양 이상");
        labels.put(LaptopQualityService.UNKNOWN_CHIP, "알 수 없는 칩");
        labels.put(LaptopQualityService.STALE_PRICE, "오래된 가격");
        labels.put(LaptopQualityService.OPTION_UNVERIFIED, "판매 옵션 미확인");
        labels.put(LaptopQualityService.OFFER_STATUS, "판매 상태");
        labels.put(LaptopQualityService.NAME_SPEC_MISMATCH, "상품명·사양 불일치");
        labels.put(LaptopQualityService.PRICE_VOLATILITY, "가격 급변동");
        labels.put(LaptopQualityService.MISSING_REQUIRED_SPEC, "필수 사양 누락");
        labels.put(LaptopQualityService.MISSING_EVIDENCE, "근거 출처 누락");
        return Map.copyOf(labels);
    }
}
