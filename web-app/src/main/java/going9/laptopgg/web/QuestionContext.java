package going9.laptopgg.web;

import going9.laptopgg.advice.AdviceService;
import going9.laptopgg.advice.NeedsQueryService;
import going9.laptopgg.advice.RecommendationNeeds;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.question.QuestionProducts;
import going9.laptopgg.web.view.ConditionChipView;
import going9.laptopgg.web.view.ConditionUrls;
import going9.laptopgg.web.view.Labels;
import going9.laptopgg.web.view.RecommendationPageModelFactory;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class QuestionContext {
    private final PublicCatalog catalog;
    private final NeedsQueryService query;
    private final RecommendationPageModelFactory factory;
    private final AdviceService advice;

    public QuestionContext(PublicCatalog catalog, NeedsQueryService query, RecommendationPageModelFactory factory,
                           AdviceService advice) {
        this.catalog = catalog;
        this.query = query;
        this.factory = factory;
        this.advice = advice;
    }

    public Map<Long, String> purchaseUrls(List<QuestionProducts.Reply> replies) {
        var ids = replies.stream()
                .flatMap(reply -> reply.products().stream())
                .map(PublicCatalogCard::id)
                .distinct()
                .toList();
        Map<Long, String> urls = new HashMap<>();
        for (var offer : catalog.publishedOffersByIds(ids)) {
            if (advice.eligible(offer)) {
                urls.put(offer.id(), offer.affiliateUrl());
            }
        }
        return urls;
    }

    public record Attachment(List<PublicCatalogCard> products, String laptopIds, String resultQuery,
                             String conditionLine, String defaultTitle) {
        public boolean present() {
            return !products.isEmpty() || resultQuery != null;
        }

        public String resultUrl() {
            return resultQuery == null ? null : "/recommends/result?" + resultQuery;
        }
    }

    public Attachment fromRequest(HttpServletRequest request) {
        var parsed = query.parse(request, false);
        return normalize(request.getParameter("laptops"), parsed.valid() ? parsed.needs() : RecommendationNeeds.empty());
    }

    public Attachment stored(String ids, String resultQuery) {
        var params = new LinkedMultiValueMap<String, String>();
        if (resultQuery != null && resultQuery.length() <= 2000) {
            try {
                for (String pair : resultQuery.split("&")) {
                    String[] parts = pair.split("=", 2);
                    if (parts.length == 2) {
                        params.add(URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                                URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
                    }
                }
            } catch (IllegalArgumentException ex) {
                params.clear();
            }
        }
        var parsed = query.parse(params, false);
        return normalize(ids, parsed.valid() ? parsed.needs() : RecommendationNeeds.empty());
    }

    private Attachment normalize(String raw, RecommendationNeeds needs) {
        List<Long> ids = raw == null || raw.length() > 2000 ? List.of() : Arrays.stream(raw.split(","))
                .filter(value -> value.matches("[1-9][0-9]{0,18}"))
                .map(value -> {
                    try {
                        return Long.valueOf(value);
                    } catch (NumberFormatException ex) {
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        var cards = catalog.cardsByIds(ids);
        var products = ids.stream().map(cards::get).filter(Objects::nonNull).limit(2).toList();
        String laptopIds = products.isEmpty() ? null : products.stream()
                .map(card -> card.id().toString())
                .collect(Collectors.joining(","));
        var params = query.toQueryParams(needs);
        String url = ConditionUrls.withConditions("/recommends/result", params);
        String resultQuery = params.isEmpty() || url.length() - url.indexOf('?') - 1 > 2000
                ? null : url.substring(url.indexOf('?') + 1);
        var chips = resultQuery == null ? List.<ConditionChipView>of() : factory.conditionChips(needs);
        String line = chips.stream().map(ConditionChipView::label).collect(Collectors.joining(" · "));
        String prefix = chips.stream()
                .filter(chip -> chip.field().equals("category") || chip.field().equals("budget"))
                .map(chip -> chip.field().equals("budget") ? Labels.wonShort(needs.budgetWon()) : chip.baseLabel())
                .collect(Collectors.joining(" "));
        String suffix = products.size() == 2 ? "둘 중 뭐가 나을까요?"
                : products.size() == 1 ? "이 노트북 사도 될까요?" : "맞는 노트북을 찾아 주세요";
        return new Attachment(products, laptopIds, resultQuery, line, (prefix.isEmpty() ? "" : prefix + ", ") + suffix);
    }
}
