package going9.laptopgg.question;

import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.catalog.PublicCatalogCard;
import org.springframework.stereotype.Service;
import java.net.URI;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class QuestionProducts {
    private static final Pattern ADDRESS = Pattern.compile("https?://[^\\s<>]+|(?<![\\w/:.])/laptops/[^\\s<>]+");
    private final PublicCatalog catalog;
    public QuestionProducts(PublicCatalog catalog) { this.catalog = catalog; }
    public record Reply(long id, boolean curator, String content, java.time.Instant createdAt,
                        List<PublicCatalogCard> products) {}
    private record Parsed(String content, List<Long> ids) {}
    public List<Reply> publicReplies(List<QuestionReply> replies) {
        Map<Long, Parsed> parsed = new LinkedHashMap<>();
        Set<Long> ids = new LinkedHashSet<>();
        for (QuestionReply reply : replies) {
            Parsed value = reply.isCurator() ? parse(reply.getContent()) : new Parsed(reply.getContent(), List.of());
            parsed.put(reply.getId(), value);
            ids.addAll(value.ids());
        }
        Map<Long, PublicCatalogCard> cards = new HashMap<>();
        if (!ids.isEmpty()) for (PublicCatalogCard card : catalog.publishedByIds(ids)) cards.put(card.id(), card);
        return replies.stream().map(reply -> {
            Parsed value = parsed.get(reply.getId());
            List<PublicCatalogCard> products = value.ids().stream().map(cards::get)
                    .filter(Objects::nonNull).limit(4).toList();
            return new Reply(reply.getId(), reply.isCurator(), value.content(), reply.getCreatedAt(), products);
        }).toList();
    }
    private static Parsed parse(String content) {
        Set<Long> ids = new LinkedHashSet<>();
        var matcher = ADDRESS.matcher(content);
        StringBuilder body = new StringBuilder();
        while (matcher.find()) {
            Long id = laptopId(matcher.group());
            if (id == null) matcher.appendReplacement(body, java.util.regex.Matcher.quoteReplacement(matcher.group()));
            else {
                ids.add(id);
                matcher.appendReplacement(body, "");
            }
        }
        matcher.appendTail(body);
        return new Parsed(body.toString().strip(), List.copyOf(ids));
    }
    private static Long laptopId(String address) {
        try {
            URI uri = URI.create(address);
            if (uri.isAbsolute() && (!"https".equals(uri.getScheme()) || !"laptopgg.com".equals(uri.getHost())
                    || uri.getPort() != -1 || uri.getUserInfo() != null)) return null;
            if (!uri.getPath().matches("/laptops/[1-9][0-9]*")) return null;
            return Long.valueOf(uri.getPath().substring("/laptops/".length()));
        } catch (IllegalArgumentException ex) { return null; }
    }
}

