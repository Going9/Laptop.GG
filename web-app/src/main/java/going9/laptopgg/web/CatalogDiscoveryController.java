package going9.laptopgg.web;

import going9.laptopgg.advice.AdviceService;
import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.catalog.InputText;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.catalog.PublicCatalogPage;
import going9.laptopgg.recommendation.Fit;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.recommendation.RecommendationEngine;
import going9.laptopgg.recommendation.RecommendationUseCase;
import going9.laptopgg.web.CatalogSeo;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@PageController
public class CatalogDiscoveryController {
    private final PublicCatalog catalog;
    private final RecommendationEngine engine;
    private final AdviceService advice;

    public CatalogDiscoveryController(PublicCatalog catalog, RecommendationEngine engine, AdviceService advice) {
        this.catalog = catalog;
        this.engine = engine;
        this.advice = advice;
    }

    @GetMapping("/laptops")
    public String directory(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String sort,
            Model model) {
        RecommendationUseCase useCase = null;
        Purpose purpose = null;
        if (category != null) {
            String raw = category;
            useCase = Arrays.stream(RecommendationUseCase.values())
                    .filter(it -> it.name().equals(raw) && it != RecommendationUseCase.NOT_SURE)
                    .findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            purpose = NeedsForm.legacyPurpose(useCase.name());
        }
        if (page < 1 || (page - 1L) * 24 > Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        String normalizedSort = normalizeSort(sort);
        String query = InputText.sanitize(q, InputText.SEARCH_MAX_LENGTH);
        if (query != null && query.isEmpty()) {
            query = null;
        }
        PublicCatalogPage result;
        Map<Long, String> affiliateUrls = new LinkedHashMap<>();
        if (useCase == null) {
            PublicCatalogPage pageResult = catalog.directoryPage(page - 1, 24, query, normalizedSort);
            if (page > 1 && page > pageResult.pages()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
            result = pageResult;
            List<Long> ids = pageResult.rows().stream().map(PublicCatalogCard::id).toList();
            for (LaptopOffer offer : catalog.publishedOffersByIds(ids)) {
                if (advice.eligible(offer)) {
                    affiliateUrls.put(offer.id(), offer.affiliateUrl());
                }
            }
        } else {
            List<PublicCatalog.PublishedLaptop> filtered = new ArrayList<>();
            for (PublicCatalog.PublishedLaptop row : catalog.publishedForDirectory()) {
                if (query != null && !query.isEmpty()) {
                    String name = row.offer().name() == null ? "" : row.offer().name();
                    if (!name.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))) {
                        continue;
                    }
                }
                if (purpose != null && !meetsPurpose(row.offer(), purpose)) {
                    continue;
                }
                filtered.add(row);
            }
            if ("price".equals(normalizedSort)) {
                filtered.sort(Comparator
                        .comparing((PublicCatalog.PublishedLaptop row) -> row.offer().priceWon(),
                                Comparator.nullsLast(Integer::compareTo))
                        .thenComparing(row -> row.offer().id(), Comparator.reverseOrder()));
            } else {
                filtered.sort(Comparator.comparing((PublicCatalog.PublishedLaptop row) -> row.offer().id()).reversed());
            }
            long total = filtered.size();
            int pages = total == 0 ? 0 : (int) Math.ceil(total / 24.0);
            if (page > 1 && page > pages) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
            int from = Math.min((page - 1) * 24, filtered.size());
            int to = Math.min(from + 24, filtered.size());
            List<PublicCatalog.PublishedLaptop> pageRows = filtered.subList(from, to);
            List<PublicCatalogCard> rows = pageRows.stream()
                    .map(PublicCatalog.PublishedLaptop::card)
                    .toList();
            for (PublicCatalog.PublishedLaptop row : pageRows) {
                if (advice.eligible(row.offer())) {
                    affiliateUrls.put(row.card().id(), row.offer().affiliateUrl());
                }
            }
            result = new PublicCatalogPage(rows, total, pages);
        }
        List<CategoryOption> categories = options();
        model.addAttribute("categories", categories);
        model.addAttribute("category", category);
        model.addAttribute("q", query == null ? "" : query);
        model.addAttribute("sort", normalizedSort);
        model.addAttribute("affiliateUrls", affiliateUrls);
        model.addAttribute("previousUrl", pageUrl(useCase, query, normalizedSort, page - 1));
        model.addAttribute("nextUrl", pageUrl(useCase, query, normalizedSort, page + 1));
        String categoryTitle = useCase == null ? "" : " · " + label(useCase);
        model.addAttribute("catalog", result);
        model.addAttribute("compareLabels", compareLabels(result.rows()));
        model.addAttribute("page", page);
        model.addAttribute("seo", new CatalogSeo(
                "노트북 도감" + categoryTitle + (page > 1 ? " · " + page + "페이지" : "") + " | LaptopGG",
                "현재 공개 중인 노트북을 모았습니다. 모델별 확인 가격과 CPU, 메모리, 저장 공간을 비교해 보세요.",
                CatalogSeo.SITE_ORIGIN + pageUrl(useCase, query, normalizedSort, page)));
        return "catalog";
    }

    private static Map<Long, String> compareLabels(List<PublicCatalogCard> rows) {
        Map<String, Integer> nameCounts = new LinkedHashMap<>();
        for (PublicCatalogCard card : rows) {
            nameCounts.merge(displayName(card), 1, Integer::sum);
        }
        Map<Long, String> bases = new LinkedHashMap<>();
        Map<String, Integer> baseCounts = new LinkedHashMap<>();
        for (PublicCatalogCard card : rows) {
            String base = displayName(card);
            if (nameCounts.getOrDefault(base, 0) > 1) {
                String specs = String.join(" · ", card.getAccessibleSpecs());
                if (!specs.isBlank()) {
                    base = base + " (" + specs + ")";
                }
            }
            bases.put(card.id(), base);
            baseCounts.merge(base, 1, Integer::sum);
        }
        Map<Long, String> labels = new LinkedHashMap<>();
        for (PublicCatalogCard card : rows) {
            String base = bases.get(card.id());
            if (baseCounts.getOrDefault(base, 0) > 1) {
                base = base + " (상품 " + card.id() + ")";
            }
            labels.put(card.id(), base + " 비교에 담기");
        }
        return Map.copyOf(labels);
    }

    private static String displayName(PublicCatalogCard card) {
        String name = card.getDisplayName();
        if (name == null || name.isBlank()) {
            return "상품 " + card.id();
        }
        return name;
    }

    private boolean meetsPurpose(LaptopOffer offer, Purpose purpose) {
        Fit fit = engine.assess(offer).fits().getOrDefault(purpose, Fit.UNKNOWN);
        return fit.ordinal() >= Fit.POSSIBLE.ordinal();
    }

    private static String normalizeSort(String sort) {
        if (sort == null || sort.isBlank() || "newest".equalsIgnoreCase(sort.trim())) {
            return "newest";
        }
        if ("price".equalsIgnoreCase(sort.trim())) {
            return "price";
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @GetMapping(value = "/sitemap.xml", produces = "application/xml;charset=UTF-8")
    @ResponseBody
    public String sitemap() {
        StringBuilder body = new StringBuilder();
        body.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?><urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">");
        loc(body, "/");
        loc(body, "/recommends");
        loc(body, "/laptops");
        loc(body, "/check");
        loc(body, "/instagram");
        for (Long id : catalog.publishedIds()) {
            loc(body, "/laptops/" + id);
        }
        body.append("</urlset>");
        return body.toString();
    }

    @GetMapping(value = "/robots.txt", produces = "text/plain;charset=UTF-8")
    @ResponseBody
    public String robots() {
        return "User-agent: *\nDisallow: /admin/\nDisallow: /api/\nDisallow: /actuator/\nSitemap: "
                + CatalogSeo.SITE_ORIGIN + "/sitemap.xml\n";
    }

    private static void loc(StringBuilder body, String path) {
        body.append("<url><loc>").append(CatalogSeo.SITE_ORIGIN).append(path).append("</loc></url>");
    }

    private static String pageUrl(RecommendationUseCase useCase, String q, String sort, int number) {
        List<String> params = new ArrayList<>();
        if (useCase != null) {
            params.add("category=" + useCase.name());
        }
        if (q != null && !q.isBlank()) {
            params.add("q=" + java.net.URLEncoder.encode(q, java.nio.charset.StandardCharsets.UTF_8));
        }
        if (sort != null && !"newest".equals(sort)) {
            params.add("sort=" + sort);
        }
        if (number > 1) {
            params.add("page=" + number);
        }
        return "/laptops" + (params.isEmpty() ? "" : "?" + String.join("&", params));
    }

    private static List<CategoryOption> options() {
        List<CategoryOption> options = new ArrayList<>();
        for (RecommendationUseCase value : RecommendationUseCase.values()) {
            if (value != RecommendationUseCase.NOT_SURE) {
                options.add(new CategoryOption(value, label(value)));
            }
        }
        return options;
    }

    private static String label(RecommendationUseCase useCase) {
        return switch (useCase) {
            case NOT_SURE -> "일상·다목적";
            case OFFICE_STUDY -> "문서·학습";
            case PORTABLE_OFFICE -> "휴대성 우선";
            case BATTERY_FIRST -> "배터리 우선";
            case CASUAL_GAME -> "가벼운 게임";
            case ONLINE_GAME -> "온라인 게임";
            case AAA_GAME -> "고사양 게임";
            case CREATOR -> "사진·영상 작업";
        };
    }

    public record CategoryOption(RecommendationUseCase value, String label) {
        public RecommendationUseCase getValue() {
            return value;
        }

        public String getLabel() {
            return label;
        }
    }
}
