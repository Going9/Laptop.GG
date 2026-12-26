package going9.laptopgg.web;

import going9.laptopgg.advice.AdviceService;
import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.ai.InterpretedProduct;
import going9.laptopgg.ai.ProductTextInterpreter;
import going9.laptopgg.catalog.LaptopDisplayTextPolicy;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.catalog.ResourceNotFoundException;
import going9.laptopgg.insight.Conditions;
import going9.laptopgg.insight.InsightEvent;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.Pick;
import going9.laptopgg.recommendation.Note;
import going9.laptopgg.recommendation.PurchaseCheck;
import going9.laptopgg.web.view.CheckPageModel;
import going9.laptopgg.web.view.ConditionUrls;
import going9.laptopgg.web.view.Labels;
import going9.laptopgg.web.view.NeedsSanitizer;
import going9.laptopgg.web.view.NoteView;
import going9.laptopgg.web.view.RecommendationPageModelFactory;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@PageController
public class CheckPageController {
    private static final Set<String> OS_CHOICES = Set.of("WINDOWS_PREINSTALLED", "WINDOWS_SELF_INSTALL", "MACOS");

    private final AdviceService advice;
    private final PublicCatalog catalog;
    private final RecommendationPageModelFactory pageModelFactory;
    private final InsightRecorder insights;
    private final ProductTextInterpreter productInterpreter;

    public CheckPageController(AdviceService advice, PublicCatalog catalog,
                               RecommendationPageModelFactory pageModelFactory,
                               InsightRecorder insights,
                               ProductTextInterpreter productInterpreter) {
        this.advice = advice;
        this.catalog = catalog;
        this.pageModelFactory = pageModelFactory;
        this.insights = insights;
        this.productInterpreter = productInterpreter;
    }

    @GetMapping("/check")
    public String check(Model model, @ModelAttribute("checkForm") CheckForm form,
                        @RequestParam(name = "interpreted", required = false) String interpreted,
                        @RequestParam(name = "step", required = false) String step,
                        HttpServletRequest request) {
        NeedsSanitizer.dropPrimaryFromAlso(form);
        List<String> errors = new ArrayList<>();
        String targetOs = normalizeTargetOs(form);
        form.setTargetOs(targetOs);
        String query = form.getQ() == null ? null : form.getQ().trim();
        boolean searched = query != null && !query.isEmpty();
        List<PublicCatalogCard> candidates = searched
                ? catalog.searchPublished(query) : List.of();
        Map<String, List<String>> conditionParams = ConditionUrls.distinctConditionParams(
                form, blankProvidedConditionKeys(request));
        boolean conditionsOnly = "conditions".equalsIgnoreCase(step == null ? "" : step.trim());
        boolean interpretedFlag = interpreted != null && !interpreted.isBlank();
        Map<Long, String> candidateUrls = candidateUrls(query, candidates, conditionParams);

        CheckPageModel.CheckResultView result = null;
        CheckPageModel.ProductCardView chosenProduct = null;
        boolean hasId = form.getId() != null && !form.getId().isBlank();
        if (hasId) {
            Long id = parsePositiveId(form.getId(), errors);
            if (id != null) {
                LaptopOffer target = advice.publishedOffer(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Laptop", id));
                PublicCatalogCard card = catalog.cardsByIds(List.of(id)).get(id);
                chosenProduct = productCard(target, card);
                if (!conditionsOnly) {
                    result = evaluate(form, target, errors);
                }
            }
        } else if (!conditionsOnly && !interpretedFlag && hasManualInput(form)) {
            AdviceService.CheckInput input = manualInput(form, targetOs, errors);
            if (input != null) {
                List<String> needsErrors = form.validate();
                if (!needsErrors.isEmpty()) {
                    errors.addAll(needsErrors);
                } else {
                    PurchaseCheck check = advice.check(form, input);
                    result = resultView(form, input, check);
                }
            }
        }
        String viewStep = result != null ? "result" : (chosenProduct != null ? "conditions" : "search");
        boolean directInputOpen = interpretedFlag
                || (searched && candidates.isEmpty())
                || (result == null && !hasId && hasManualInput(form));
        CheckPageModel page = new CheckPageModel(form, searched, candidates, result,
                List.copyOf(errors), chosenProduct, viewStep);
        model.addAttribute("checkPage", page);
        model.addAttribute("checkForm", form);
        model.addAttribute("needsForm", form);
        model.addAttribute("formPage", pageModelFactory.formPage());
        model.addAttribute("candidateUrls", candidateUrls);
        model.addAttribute("checkExtraConditionParams", ConditionUrls.withoutVisibleCheckKeys(conditionParams));
        model.addAttribute("interpreted", interpretedFlag);
        model.addAttribute("directInputOpen", directInputOpen);
        model.addAttribute("checkStep", viewStep);
        model.addAttribute("seo", new CatalogSeo(
                "구매 전 노트북 점검 | LaptopGG",
                "상품을 사기 전에 용도별 성능과 가격, 빠진 정보를 확인하고 판매자에게 물어볼 질문을 정리해 보세요.",
                CatalogSeo.SITE_ORIGIN + "/check"));
        model.addAttribute("noindex", false);
        if (result != null && !InsightHttp.isBot(request)) {
            recordCheckDone(form, result);
        }
        return "check";
    }

    @PostMapping("/check/interpret")
    public ModelAndView interpret(
            @RequestParam(name = "text", required = false) String text,
            HttpServletRequest request) {
        String fetchSite = request.getHeader("Sec-Fetch-Site");
        if (fetchSite != null && "cross-site".equalsIgnoreCase(fetchSite.trim())) {
            return error(HttpStatus.FORBIDDEN, "요청을 처리할 수 없어요", "다른 사이트에서 보낸 요청은 처리하지 않아요.");
        }
        String raw = text == null ? "" : text;
        if (raw.strip().isEmpty()) {
            return error(HttpStatus.BAD_REQUEST, "입력한 내용을 확인해 주세요", "상품 문구를 적어 주세요.");
        }
        if (raw.length() > 500) {
            return error(HttpStatus.BAD_REQUEST, "입력한 내용을 확인해 주세요", "상품 문구는 500자까지 적을 수 있어요.");
        }
        InterpretedProduct product;
        try {
            product = productInterpreter.interpret(raw, ClientKeys.of(request));
        } catch (RuntimeException ex) {
            return error(HttpStatus.BAD_REQUEST, "입력한 내용을 확인해 주세요",
                    "상품 문구를 해석하지 못했어요. 직접 입력해 주세요.");
        }
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath("/check");
        String name = productName(product);
        if (StringUtils.hasText(name)) builder.queryParam("name", name);
        if (product.priceWon() != null) builder.queryParam("price", product.priceWon());
        if (StringUtils.hasText(product.cpu())) builder.queryParam("cpu", product.cpu());
        if (StringUtils.hasText(product.gpu())) builder.queryParam("gpu", product.gpu());
        if (product.ramGb() != null) builder.queryParam("ram", product.ramGb());
        if (product.storageGb() != null) builder.queryParam("storage", product.storageGb());
        if (product.screenInch() != null) builder.queryParam("screen", product.screenInch());
        if (product.weightKg() != null) builder.queryParam("weight", compact(product.weightKg()));
        if (StringUtils.hasText(product.os())) builder.queryParam("targetOs", product.os());
        if (product.ramUpgradeable() != null) {
            builder.queryParam("ramUpgradeable", product.ramUpgradeable());
        }
        builder.queryParam("interpreted", "1");
        RedirectView redirect = new RedirectView(builder.build().encode().toUriString(), true);
        redirect.setStatusCode(HttpStatus.SEE_OTHER);
        redirect.setExposeModelAttributes(false);
        redirect.setExpandUriTemplateVariables(false);
        redirect.setPropagateQueryParams(false);
        return new ModelAndView(redirect);
    }

    private static String productName(InterpretedProduct product) {
        boolean hasManufacturer = StringUtils.hasText(product.manufacturer());
        boolean hasModel = StringUtils.hasText(product.modelCode());
        if (hasManufacturer && hasModel) {
            return product.manufacturer().trim() + " " + product.modelCode().trim();
        }
        if (hasModel) return product.modelCode().trim();
        if (hasManufacturer) return product.manufacturer().trim();
        return null;
    }

    private ModelAndView error(HttpStatus status, String title, String message) {
        Map<String, Object> model = new LinkedHashMap<>();
        model.put("statusCode", status.value());
        model.put("errorTitle", title);
        model.put("errorMessage", message);
        ModelAndView mav = new ModelAndView("error/application-error", model);
        mav.setStatus(status);
        return mav;
    }

    private void recordCheckDone(CheckForm form, CheckPageModel.CheckResultView result) {
        try {
            Conditions conditions = new Conditions(
                    form.effectivePurpose(),
                    form.effectiveBudgetWon(),
                    form.effectiveCarry(),
                    form.effectiveOsChoices());
            insights.record(InsightEvent.CHECK_DONE, "check", result.targetId(), conditions);
        } catch (RuntimeException ignored) {
            // Check rendering must not depend on analytics storage.
        }
    }

    private static Map<Long, String> candidateUrls(
            String query, List<PublicCatalogCard> candidates, Map<String, List<String>> conditionParams) {
        Map<Long, String> urls = new LinkedHashMap<>();
        if (candidates.isEmpty()) {
            return urls;
        }
        for (PublicCatalogCard candidate : candidates) {
            Map<String, List<String>> params = new LinkedHashMap<>(
                    ConditionUrls.withIdAndQuery(candidate.id(), conditionParams, query));
            params.put("step", List.of("conditions"));
            urls.put(candidate.id(), ConditionUrls.withConditions("/check", params));
        }
        return urls;
    }

    private static Set<String> blankProvidedConditionKeys(HttpServletRequest request) {
        Map<String, String[]> parameters = request.getParameterMap();
        Set<String> keys = new java.util.LinkedHashSet<>();
        for (String key : ConditionUrls.CONDITION_ORDER) {
            if (!parameters.containsKey(key)) {
                continue;
            }
            String[] values = parameters.get(key);
            if (values == null || values.length == 0) {
                continue;
            }
            boolean allBlank = true;
            for (String value : values) {
                if (value != null && !value.isBlank()) {
                    allBlank = false;
                    break;
                }
            }
            if (allBlank) {
                keys.add(key);
            }
        }
        return keys;
    }

    private static String compact(double value) {
        return java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private CheckPageModel.CheckResultView evaluate(CheckForm form, LaptopOffer target, List<String> errors) {
        List<String> needsErrors = form.validate();
        if (!needsErrors.isEmpty()) {
            errors.addAll(needsErrors);
            return null;
        }
        PurchaseCheck check = advice.check(form, target);
        return resultView(form, null, check);
    }

    private CheckPageModel.CheckResultView resultView(CheckForm form, AdviceService.CheckInput manual,
                                                      PurchaseCheck check) {
        LaptopOffer evaluatedOffer = check.evaluated().map(Pick::offer).orElse(null);
        LaptopOffer target = evaluatedOffer;
        String targetName = target != null ? displayName(target)
                : (manual == null ? null : LaptopDisplayTextPolicy.displayName(
                        manual.name(), manual.ram(), manual.storage(), manual.os()));
        Integer targetPrice = target != null ? target.priceWon() : (manual == null ? null : manual.price());
        Long targetId = target != null && target.id() > 0 ? target.id() : null;
        PublicCatalogCard targetCard = targetId == null ? null
                : catalog.cardsByIds(List.of(targetId)).get(targetId);
        CheckPageModel.ProductCardView product = target == null ? null : productCard(target, targetCard);
        String purchaseUrl = null;
        if (check.purchasable() && target != null && target.id() > 0 && advice.eligible(target)) {
            purchaseUrl = target.affiliateUrl();
        }
        CheckPageModel.ProductCardView better = null;
        if (check.betterOption().isPresent()) {
            LaptopOffer other = check.betterOption().get();
            PublicCatalogCard otherCard = catalog.cardsByIds(List.of(other.id())).get(other.id());
            better = productCard(other, otherCard);
        }
        String recommendationUrl = ConditionUrls.withConditions("/recommends/result", form.toQueryParams());
        return new CheckPageModel.CheckResultView(
                check.verdict().name(),
                Labels.verdict(check.verdict()),
                targetId,
                targetName,
                targetPrice,
                RecommendationPageModelFactory.conditionLine(form.toBuyerNeeds()),
                check.evaluated().map(pageModelFactory::pickView).orElse(null),
                check.passed().stream().map(NoteView::from).toList(),
                check.warnings().stream().map(NoteView::from).toList(),
                check.unknowns().stream().map(NoteView::from).toList(),
                check.sellerQuestions(),
                better,
                check.purchasable(),
                purchaseUrl,
                product,
                recommendationUrl);
    }

    private static CheckPageModel.ProductCardView productCard(LaptopOffer offer, PublicCatalogCard card) {
        String name = displayName(offer);
        String meta = productMeta(offer);
        String imageUrl = card == null ? null : card.imageUrl();
        return new CheckPageModel.ProductCardView(
                offer.id() > 0 ? offer.id() : null, name, imageUrl, meta, offer.priceWon(),
                LaptopDisplayTextPolicy.needsSeparateWindowsCost(offer.os()));
    }

    private static String displayName(LaptopOffer offer) {
        return LaptopDisplayTextPolicy.displayName(offer.name(), offer.ramGb(), offer.storageGb(),
                LaptopDisplayTextPolicy.humanizeOs(offer.os()));
    }

    private static String productMeta(LaptopOffer offer) {
        List<String> parts = new ArrayList<>();
        String cpu = offer.cpu();
        if (cpu == null || cpu.isBlank()) {
            cpu = LaptopDisplayTextPolicy.cpuLabel(offer.cpuManufacturer(), offer.cpu());
        }
        if (cpu != null && !cpu.isBlank()) {
            parts.add(cpu.trim());
        }
        if (offer.ramGb() != null || offer.storageGb() != null) {
            List<String> capacity = new ArrayList<>();
            if (offer.ramGb() != null) capacity.add(offer.ramGb() + "GB");
            if (offer.storageGb() != null) capacity.add(offer.storageGb() + "GB");
            parts.add(String.join("/", capacity));
        }
        return String.join(" · ", parts);
    }

    private String normalizeTargetOs(CheckForm form) {
        String explicit = strip(form.getTargetOs());
        List<String> values = form.getOs();
        List<String> allowed = new ArrayList<>();
        String legacyTarget = null;
        int nonBlankCount = 0;
        if (values != null) {
            for (String raw : values) {
                if (raw == null || raw.isBlank()) {
                    continue;
                }
                nonBlankCount++;
                String trimmed = raw.trim();
                String upper = trimmed.toUpperCase(Locale.ROOT);
                if (OS_CHOICES.contains(upper)) {
                    allowed.add(upper);
                } else if (legacyTarget == null) {
                    legacyTarget = trimmed;
                }
            }
        }
        String targetOs = explicit != null ? explicit : legacyTarget;
        if (targetOs != null) {
            if (!allowed.isEmpty()) {
                form.setOs(allowed);
            } else {
                form.setOs(new ArrayList<>(List.of(inferOsChoice(targetOs))));
            }
        } else if (values != null && allowed.size() != nonBlankCount) {
            form.setOs(allowed);
        }
        return targetOs;
    }

    private static String inferOsChoice(String targetOs) {
        String lower = targetOs.toLowerCase(Locale.ROOT);
        if (lower.startsWith("macos") || lower.contains("mac os")) {
            return "MACOS";
        }
        if (lower.contains("freedos") || lower.contains("free dos") || lower.contains("프리도스")
                || lower.contains("linux") || lower.contains("리눅스")) {
            return "WINDOWS_SELF_INSTALL";
        }
        return "WINDOWS_PREINSTALLED";
    }

    private static String strip(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean hasManualInput(CheckForm form) {
        return notBlank(form.getName()) || notBlank(form.getPrice()) || notBlank(form.getCpu())
                || notBlank(form.getGpu()) || notBlank(form.getRam()) || notBlank(form.getStorage())
                || notBlank(form.getScreen()) || notBlank(form.getWeight())
                || notBlank(form.getTargetOs())
                || notBlank(form.getRamUpgradeable());
    }

    private AdviceService.CheckInput manualInput(CheckForm form, String targetOs, List<String> errors) {
        String name = form.getName() == null ? null : form.getName().trim();
        if (name == null || name.isEmpty()) {
            errors.add("상품명을 입력해 주세요.");
        } else if (name.length() > 255) {
            errors.add("상품명은 255자 이하로 입력해 주세요.");
        }
        Integer price = parseOptionalInt(form.getPrice(), "가격", errors);
        if (price == null && notBlank(form.getPrice())) {
            // parse error already added
        } else if (price == null) {
            errors.add("가격을 입력해 주세요.");
        } else if (price <= 0) {
            errors.add("가격은 0원보다 커야 해요.");
        }
        Integer ram = parseOptionalInt(form.getRam(), "RAM", errors);
        if (ram != null && (ram < 1 || ram > 2048)) {
            errors.add("RAM은 1~2048GB로 입력해 주세요.");
        }
        Integer storage = parseOptionalInt(form.getStorage(), "저장 공간", errors);
        if (storage != null && (storage < 1 || storage > 131072)) {
            errors.add("저장 공간은 1~131072GB로 입력해 주세요.");
        }
        Integer screen = parseOptionalInt(form.getScreen(), "화면 크기", errors);
        if (screen != null && (screen < 1 || screen > 30)) {
            errors.add("화면 크기는 1~30형으로 입력해 주세요.");
        }
        Double weight = parseOptionalDouble(form.getWeight(), "무게", errors);
        if (weight != null && (weight <= 0 || weight > 20)) {
            errors.add("무게는 0보다 크고 20kg 이하여야 해요.");
        }
        Boolean upgradeable = null;
        if (notBlank(form.getRamUpgradeable())) {
            String normalized = form.getRamUpgradeable().trim().toLowerCase(Locale.ROOT);
            if (Set.of("true", "1", "on", "yes").contains(normalized)) {
                upgradeable = true;
            } else if (Set.of("false", "0", "off", "no").contains(normalized)) {
                upgradeable = false;
            } else {
                errors.add("RAM 증설 가능 값은 true 또는 false로 입력해 주세요.");
            }
        }
        if (!errors.isEmpty()) {
            return null;
        }
        String cpu = notBlank(form.getCpu()) ? form.getCpu().trim() : null;
        String gpu = notBlank(form.getGpu()) ? form.getGpu().trim() : null;
        if (cpu != null && cpu.length() > 255) errors.add("CPU는 255자 이하로 입력해 주세요.");
        if (gpu != null && gpu.length() > 255) errors.add("GPU는 255자 이하로 입력해 주세요.");
        if (!errors.isEmpty()) {
            return null;
        }
        return new AdviceService.CheckInput(name, price, cpu, gpu, ram, storage, screen, weight,
                targetOs, upgradeable);
    }

    private static Long parsePositiveId(String raw, List<String> errors) {
        try {
            long id = Long.parseLong(raw.trim());
            if (id <= 0) {
                errors.add("상품 id는 양의 정수여야 해요.");
                return null;
            }
            return id;
        } catch (NumberFormatException ex) {
            errors.add("상품 id는 숫자로 입력해 주세요.");
            return null;
        }
    }

    private static Integer parseOptionalInt(String raw, String label, List<String> errors) {
        if (!notBlank(raw)) {
            return null;
        }
        try {
            return Integer.valueOf(raw.trim());
        } catch (NumberFormatException ex) {
            errors.add(label + "은(는) 정수로 입력해 주세요.");
            return null;
        }
    }

    private static Double parseOptionalDouble(String raw, String label, List<String> errors) {
        if (!notBlank(raw)) {
            return null;
        }
        try {
            double value = Double.parseDouble(raw.trim());
            if (!Double.isFinite(value)) {
                errors.add(label + "은(는) 숫자로 입력해 주세요.");
                return null;
            }
            return value;
        } catch (NumberFormatException ex) {
            errors.add(label + "은(는) 숫자로 입력해 주세요.");
            return null;
        }
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
