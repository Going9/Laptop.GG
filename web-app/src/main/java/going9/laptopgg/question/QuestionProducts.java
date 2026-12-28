package going9.laptopgg.question;

import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class QuestionProducts {
    private static final Pattern ADDRESS = Pattern.compile(
            "(?:https://laptopgg\\.com|(?<![\\p{L}\\p{N}_/:.]))/laptops/([1-9][0-9]*)(?![0-9/])(?:[?#][^\\s<>]*)?");

    private final PublicCatalog catalog;
    private final going9.laptopgg.advice.AdviceService advice;

    public QuestionProducts(PublicCatalog catalog, going9.laptopgg.advice.AdviceService advice) {
        this.catalog = catalog;
        this.advice = advice;
    }

    public record Reply(long id, boolean curator, String content, Instant createdAt, List<PublicCatalogCard> products) {
    }

    private record Parsed(String content, List<Long> ids) {
    }

    public List<Reply> publicReplies(List<QuestionReply> replies) {
        Map<Long, Parsed> parsed = new LinkedHashMap<>();
        Set<Long> ids = new LinkedHashSet<>();
        for (QuestionReply reply : replies) {
            Parsed value = reply.isCurator() ? parse(reply.getContent()) : new Parsed(reply.getContent(), List.of());
            parsed.put(reply.getId(), value);
            ids.addAll(value.ids());
        }
        Map<Long, PublicCatalogCard> cards = new HashMap<>();
        if (!ids.isEmpty()) {
            for (PublicCatalogCard card : catalog.publishedByIds(ids)) {
                cards.put(card.id(), card);
            }
        }
        return replies.stream().map(reply -> {
            Parsed value = parsed.get(reply.getId());
            List<PublicCatalogCard> products = value.ids().stream().map(cards::get)
                    .filter(Objects::nonNull).limit(4).toList();
            return new Reply(reply.getId(), reply.isCurator(), value.content(), reply.getCreatedAt(), products);
        }).toList();
    }

    public Map<Long, String> purchaseUrls(List<Reply> replies) {
        var ids = replies.stream().flatMap(reply -> reply.products().stream()).map(PublicCatalogCard::id).distinct().toList();
        Map<Long, String> urls = new HashMap<>();
        for (var offer : catalog.publishedOffersByIds(ids)) {
            if (advice.eligible(offer)) urls.put(offer.id(), offer.affiliateUrl());
        }
        return urls;
    }

    private static Parsed parse(String content) {
        Set<Long> ids = new LinkedHashSet<>();
        var matcher = ADDRESS.matcher(content);
        StringBuilder body = new StringBuilder();
        while (matcher.find()) {
            try {
                ids.add(Long.valueOf(matcher.group(1)));
                matcher.appendReplacement(body, "");
            } catch (NumberFormatException ex) {
                // IDs outside the database range remain plain text.
            }
        }
        matcher.appendTail(body);
        return new Parsed(body.toString().strip(), List.copyOf(ids));
    }
}
