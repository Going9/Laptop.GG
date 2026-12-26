package going9.laptopgg.web;

import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.insight.Conditions;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.web.view.Labels;
import going9.laptopgg.web.view.NeedsSanitizer;
import going9.laptopgg.web.view.RecommendationPageModelFactory;
import going9.laptopgg.web.view.RecommendationResultPageModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@PageController
public class RecommendationPageController {
    private static final List<String> QUESTION_ORDER = List.of("PURPOSE", "CARRY", "BUDGET", "OS");
    private final RecommendationPageModelFactory factory;
    private final InsightRecorder insights;

    public RecommendationPageController(RecommendationPageModelFactory factory, InsightRecorder insights) {
        this.factory = factory;
        this.insights = insights;
    }

    @GetMapping("/recommends")
    public String showRecommendationForm(
            Model model,
            @ModelAttribute("needsForm") NeedsForm needsForm,
            @RequestParam(name = "from", required = false) String from,
            @RequestParam(name = "ask", required = false) List<String> ask) {
        boolean fromText = "text".equalsIgnoreCase(from == null ? "" : from.trim());
        List<String> asked = fromText ? parseAsked(ask) : List.of();
        if (fromText) {
            if (asked.contains("BUDGET") && !needsForm.isBudgetProvided()) needsForm.setBudget("");
            if (asked.contains("PURPOSE") && !needsForm.isPurposeProvided()) needsForm.setPurpose("");
            if (asked.contains("CARRY") && !needsForm.isCarryProvided()) needsForm.setCarry("");
        }
        NeedsSanitizer.dropPrimaryFromAlso(needsForm);
        model.addAttribute("seo", new CatalogSeo(
                "Laptop.GG · 노트북 추천",
                "예산과 하는 일, 휴대 조건을 고르면 조건에 맞는 노트북을 골라 드려요.",
                CatalogSeo.SITE_ORIGIN + "/recommends"));
        model.addAttribute("noindex", false);
        model.addAttribute("needsForm", needsForm);
        model.addAttribute("formPage", factory.formPage());
        model.addAttribute("fromText", fromText);
        model.addAttribute("asked", asked);
        model.addAttribute("interpretSummary", fromText ? interpretSummary(needsForm, asked) : List.of());
        model.addAttribute("firstAskAnchorId", fromText ? firstAskAnchor(asked) : null);
        model.addAttribute("firstAskLabel", fromText ? firstAskLabel(asked) : null);
        model.addAttribute("detailsOpen", detailsOpen(needsForm));
        return "recommendation-form";
    }

    @GetMapping("/recommends/result")
    public String showRecommendationResult(
            Model model,
            @ModelAttribute("needsForm") NeedsForm needsForm) {
        RecommendationResultPageModel result = factory.resultPage(needsForm);
        model.addAttribute("noindex", true);
        model.addAttribute("needsForm", needsForm);
        model.addAttribute("result", result);
        if (result.errors().isEmpty()) {
            recordResult(result);
        }
        return "recommendation-result";
    }

    @PostMapping("/recommends")
    public ResponseEntity<Void> legacyRecommendationSubmit(
            @RequestParam MultiValueMap<String, String> parameters) {
        URI location = UriComponentsBuilder.fromPath("/recommends/result")
                .queryParams(parameters)
                .build()
                .encode()
                .toUri();
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(location).build();
    }

    private void recordResult(RecommendationResultPageModel result) {
        try {
            Purpose purpose = result.trackingPurpose() == null ? null : Purpose.valueOf(result.trackingPurpose());
            Carry carry = result.trackingCarry() == null ? null : Carry.valueOf(result.trackingCarry());
            Set<OsChoice> os = new LinkedHashSet<>();
            if (result.trackingOs() != null && !result.trackingOs().isBlank()) {
                for (String value : result.trackingOs().split(",")) {
                    if (!value.isBlank()) {
                        os.add(OsChoice.valueOf(value.trim()));
                    }
                }
            }
            Conditions conditions = new Conditions(purpose, result.trackingBudgetWon(), carry, os);
            if (result.a() != null) {
                insights.record(InsightEvent.RESULT_SHOWN, "A", result.a().id(), conditions);
            } else {
                insights.record(InsightEvent.RESULT_EMPTY, "", null, conditions);
            }
        } catch (RuntimeException ignored) {
            // Result rendering must not depend on analytics storage.
        }
    }

    private static List<String> parseAsked(List<String> raw) {
        if (raw == null) {
            return List.of();
        }
        Set<String> values = new LinkedHashSet<>();
        for (String item : raw) {
            if (item == null) continue;
            String normalized = item.trim().toUpperCase(Locale.ROOT);
            if (QUESTION_ORDER.contains(normalized)) {
                values.add(normalized);
            }
        }
        List<String> ordered = new ArrayList<>();
        for (String question : QUESTION_ORDER) {
            if (values.contains(question)) ordered.add(question);
        }
        return List.copyOf(ordered);
    }

    private static String firstAskAnchor(List<String> asked) {
        if (asked.isEmpty()) return null;
        return switch (asked.get(0)) {
            case "BUDGET" -> "field-budget";
            case "PURPOSE" -> "field-purpose";
            case "CARRY" -> "field-carry";
            case "OS" -> "field-os";
            default -> null;
        };
    }

    private static String firstAskLabel(List<String> asked) {
        if (asked.isEmpty()) return null;
        return switch (asked.get(0)) {
            case "BUDGET" -> "예산부터 알려 주세요";
            case "PURPOSE" -> "주로 하는 일부터 알려 주세요";
            case "CARRY" -> "들고 다니는 빈도부터 알려 주세요";
            case "OS" -> "운영체제부터 알려 주세요";
            default -> null;
        };
    }

    private static List<String> interpretSummary(NeedsForm form, List<String> asked) {
        List<String> summary = new ArrayList<>();
        Purpose primary = form.effectivePurpose();
        List<String> purposes = new ArrayList<>();
        if (primary != null) {
            purposes.add(Labels.needsPurpose(primary));
        }
        for (String value : form.getAlso()) {
            if (value == null || value.isBlank()) continue;
            try {
                Purpose secondary = Purpose.valueOf(value.trim().toUpperCase(Locale.ROOT));
                if (secondary != primary) purposes.add(Labels.needsPurpose(secondary));
            } catch (IllegalArgumentException ignored) {
                // Invalid secondary values are reported on submit.
            }
        }
        if (!purposes.isEmpty()) summary.add(String.join(", ", purposes));

        Carry carry = form.effectiveCarry();
        if (carry != null) summary.add(Labels.carry(carry));
        Integer budget = form.effectiveBudgetWon();
        if (budget != null && budget > 0) summary.add("최대 " + Labels.wonShort(budget));
        if (!asked.contains("OS") && !form.getOs().isEmpty()) {
            Set<OsChoice> choices = new LinkedHashSet<>();
            for (String value : form.getOs()) {
                if (value == null || value.isBlank()) continue;
                try {
                    choices.add(OsChoice.valueOf(value.trim().toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException ignored) {
                    // Invalid operating system values are reported on submit.
                }
            }
            List<String> osLabels = new ArrayList<>();
            if (choices.contains(OsChoice.WINDOWS_SELF_INSTALL)) {
                osLabels.add(Labels.os(OsChoice.WINDOWS_SELF_INSTALL));
            } else if (choices.contains(OsChoice.WINDOWS_PREINSTALLED)) {
                osLabels.add(Labels.os(OsChoice.WINDOWS_PREINSTALLED));
            }
            if (choices.contains(OsChoice.MACOS)) {
                osLabels.add(Labels.os(OsChoice.MACOS));
            }
            if (!osLabels.isEmpty()) summary.add(String.join(", ", osLabels));
        }
        String rawWeight = form.getMaxWeight() != null && !form.getMaxWeight().isBlank()
                ? form.getMaxWeight() : form.getMaxWeightKg();
        if (rawWeight != null && !rawWeight.isBlank()) summary.add("무게 " + rawWeight.trim() + "kg 이하");
        if (form.getMinRam() != null && !form.getMinRam().isBlank()) {
            summary.add("최소 메모리 " + form.getMinRam().trim() + "GB");
        }
        if ("true".equalsIgnoreCase(form.getRamUpgrade())) summary.add("메모리 추가 가능");
        if (form.getMinStorage() != null && !form.getMinStorage().isBlank()) {
            summary.add("저장 공간 " + form.getMinStorage().trim() + "GB 이상");
        }
        if (form.getMinScreen() != null && !form.getMinScreen().isBlank()
                && form.getMaxScreen() != null && !form.getMaxScreen().isBlank()) {
            summary.add("화면 " + form.getMinScreen().trim() + "~" + form.getMaxScreen().trim() + "형");
        } else if (form.getMinScreen() != null && !form.getMinScreen().isBlank()) {
            summary.add("화면 " + form.getMinScreen().trim() + "형 이상");
        } else if (form.getMaxScreen() != null && !form.getMaxScreen().isBlank()) {
            summary.add("화면 " + form.getMaxScreen().trim() + "형 이하");
        }
        if (form.getPriority() != null && !form.getPriority().isBlank()
                && !"BALANCED".equalsIgnoreCase(form.getPriority().trim())) {
            summary.add("우선순위 " + switch (form.getPriority().trim().toUpperCase(Locale.ROOT)) {
                case "PERFORMANCE" -> "성능";
                case "PORTABILITY" -> "휴대성";
                default -> "균형";
            });
        }
        if ("true".equalsIgnoreCase(form.getLicense())) summary.add("윈도우 라이선스 있음");
        if ("true".equalsIgnoreCase(form.getCharger())) summary.add("충전기 함께 휴대");
        if (summary.isEmpty()) summary.add("아직 파악한 조건이 없어요.");
        return List.copyOf(summary);
    }

    private static boolean detailsOpen(NeedsForm form) {
        return hasText(form.getMaxWeight()) || hasText(form.getMaxWeightKg())
                || hasText(form.getMinRam()) || hasText(form.getRamUpgrade())
                || hasText(form.getMinStorage()) || hasText(form.getMinScreen())
                || hasText(form.getMaxScreen())
                || form.getMust().stream().anyMatch(RecommendationPageController::hasText)
                || (hasText(form.getPriority()) && !"BALANCED".equalsIgnoreCase(form.getPriority().trim()))
                || "true".equalsIgnoreCase(form.getLicense())
                || "true".equalsIgnoreCase(form.getCharger());
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
