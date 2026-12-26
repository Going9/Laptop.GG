package going9.laptopgg.web;

import going9.laptopgg.advice.AdviceService;
import going9.laptopgg.catalog.InputText;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.catalog.PublicCatalogPage;
import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.RecommendationEngine;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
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
    public Object directory(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String sort,
            Model model) {
        if (page < 1 || (page - 1L) * 24 > Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        String query = InputText.sanitize(q, InputText.SEARCH_MAX_LENGTH);
        if (query != null && query.isEmpty()) {
            query = null;
        }
        String requestedSort = normalizeSort(sort);
        CatalogCategory selected = CatalogCategory.ALL;
        if (category != null) {
            CatalogCategory legacy = CatalogCategory.fromLegacy(category);
            if (legacy != null) {
                String target = pageUrl(legacy == CatalogCategory.ALL ? null : legacy, query, requestedSort, page);
                return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY)
                        .location(URI.create(target))
                        .build();
            }
            selected = CatalogCategory.fromName(category);
            if (selected == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
        }
        if (requestedSort != null && requestedSort.equals(selected.defaultSort())) {
            requestedSort = null;
        }
        String effectiveSort = requestedSort == null ? selected.defaultSort() : requestedSort;

        List<PublicCatalog.PublishedLaptop> filtered = new ArrayList<>();
        for (PublicCatalog.PublishedLaptop row : catalog.publishedForDirectory()) {
            if (!CatalogSearch.matches(row.offer().name(), query)) {
                continue;
            }
            if (!selected.matches(row.offer(), engine)) {
                continue;
            }
            filtered.add(row);
        }
        filtered.sort(comparator(effectiveSort));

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
        Map<Long, String> affiliateUrls = new LinkedHashMap<>();
        for (PublicCatalog.PublishedLaptop row : pageRows) {
            if (advice.eligible(row.offer())) {
                affiliateUrls.put(row.card().id(), row.offer().affiliateUrl());
            }
        }
        PublicCatalogPage result = new PublicCatalogPage(rows, total, pages);

        List<CategoryOption> categories = new ArrayList<>();
        Map<String, String> categoryUrls = new LinkedHashMap<>();
        for (CatalogCategory value : CatalogCategory.values()) {
            if (value == CatalogCategory.ALL) {
                continue;
            }
            String label = value == selected ? value.label() + " " + total : value.label();
            categories.add(new CategoryOption(value, label));
            categoryUrls.put(value.name(), pageUrl(value, query, requestedSort, 1));
        }
        String allLabel = selected == CatalogCategory.ALL ? "전체 " + total : "전체";
        String categoryName = selected == CatalogCategory.ALL ? null : selected.name();
        model.addAttribute("categories", categories);
        model.addAttribute("category", categoryName);
        model.addAttribute("categoryUrls", categoryUrls);
        model.addAttribute("allLabel", allLabel);
        model.addAttribute("allUrl", pageUrl(CatalogCategory.ALL, query, requestedSort, 1));
        model.addAttribute("q", query == null ? "" : query);
        model.addAttribute("sort", effectiveSort);
        model.addAttribute("affiliateUrls", affiliateUrls);
        model.addAttribute("previousUrl", pageUrl(selected, query, requestedSort, page - 1));
        model.addAttribute("nextUrl", pageUrl(selected, query, requestedSort, page + 1));
        String categoryTitle = selected == CatalogCategory.ALL ? "" : " · " + selected.label();
        model.addAttribute("catalog", result);
        model.addAttribute("compareLabels", compareLabels(result.rows()));
        model.addAttribute("page", page);
        model.addAttribute("seo", new CatalogSeo(
                "노트북 도감" + categoryTitle + (page > 1 ? " · " + page + "페이지" : "") + " | LaptopGG",
                "현재 공개 중인 노트북을 모았습니다. 모델별 확인 가격과 CPU, 메모리, 저장 공간을 비교해 보세요.",
                CatalogSeo.SITE_ORIGIN + pageUrl(selected, query, requestedSort, page)));
        return "catalog";
    }

    private static Comparator<PublicCatalog.PublishedLaptop> comparator(String sort) {
        return switch (sort) {
            case "price" -> Comparator
                    .comparing((PublicCatalog.PublishedLaptop row) -> row.card().getVisiblePrice(),
                            Comparator.nullsLast(Integer::compareTo))
                    .thenComparing(row -> row.offer().id(), Comparator.reverseOrder());
            case "weight" -> Comparator
                    .comparing((PublicCatalog.PublishedLaptop row) -> row.offer().weightKg(),
                            Comparator.nullsLast(Double::compareTo))
                    .thenComparing(row -> row.offer().id(), Comparator.reverseOrder());
            default -> Comparator.comparing((PublicCatalog.PublishedLaptop row) -> row.offer().id()).reversed();
        };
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

    private static String normalizeSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return null;
        }
        String normalized = sort.trim().toLowerCase(java.util.Locale.ROOT);
        if ("newest".equals(normalized) || "price".equals(normalized) || "weight".equals(normalized)) {
            return normalized;
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @GetMapping("/check")
    public ResponseEntity<Void> legacyCheck(
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String q) {
        String target = "/laptops";
        if (id != null && !id.isBlank()) {
            String trimmed = id.trim();
            if (trimmed.matches("[1-9][0-9]*")) {
                target = "/laptops/" + trimmed;
            }
        } else if (q != null) {
            String query = InputText.sanitize(q, InputText.SEARCH_MAX_LENGTH);
            if (query != null && !query.isEmpty()) {
                target = "/laptops?q=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
            }
        }
        return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY)
                .location(URI.create(target))
                .build();
    }

    @GetMapping(value = "/sitemap.xml", produces = "application/xml;charset=UTF-8")
    @ResponseBody
    public String sitemap() {
        StringBuilder body = new StringBuilder();
        body.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?><urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">");
        loc(body, "/");
        loc(body, "/recommends");
        loc(body, "/laptops");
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

    private static String pageUrl(CatalogCategory category, String q, String sort, int number) {
        List<String> params = new ArrayList<>();
        if (category != null && category != CatalogCategory.ALL) {
            params.add("category=" + category.name());
        }
        if (q != null && !q.isBlank()) {
            params.add("q=" + URLEncoder.encode(q, StandardCharsets.UTF_8));
        }
        if (sort != null && !sort.isBlank()) {
            params.add("sort=" + sort);
        }
        if (number > 1) {
            params.add("page=" + number);
        }
        return "/laptops" + (params.isEmpty() ? "" : "?" + String.join("&", params));
    }

    public record CategoryOption(CatalogCategory value, String label) {
        public CatalogCategory getValue() {
            return value;
        }

        public String getLabel() {
            return label;
        }
    }
}
