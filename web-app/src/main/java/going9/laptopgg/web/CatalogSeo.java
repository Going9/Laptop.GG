package going9.laptopgg.web;

import going9.laptopgg.catalog.LaptopDetail;
import going9.laptopgg.catalog.LaptopDisplayTextPolicy;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record CatalogSeo(
        String title,
        String description,
        String url,
        String type,
        String image,
        String json
) {
    public static final String SITE_ORIGIN = "https://laptopgg.com";
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    public CatalogSeo(String title, String description, String url) {
        this(title, description, url, "website", null, null);
    }

    public static CatalogSeo product(LaptopDetail item) {
        String url = SITE_ORIGIN + "/laptops/" + item.id();
        List<String> facts = new ArrayList<>();
        String displayCpu = LaptopDisplayTextPolicy.cpuLabel(item.cpuManufacturer(), item.cpu());
        if (displayCpu != null) {
            facts.add(displayCpu);
        }
        if (item.ramSize() != null) {
            facts.add("메모리 " + item.ramSize() + "GB");
        }
        if (item.storageCapacity() != null) {
            facts.add("저장공간 " + item.storageCapacity() + "GB");
        }
        StringBuilder descriptionBuilder = new StringBuilder(item.name());
        for (String fact : facts) {
            descriptionBuilder.append(" · ").append(fact);
        }
        String description = descriptionBuilder.toString();
        if (description.length() > 175) {
            description = description.substring(0, 175);
        }
        String title = item.name() + " 사양·확인 가격 | LaptopGG";
        String image = validImage(item.imageUrl()) ? item.imageUrl() : null;
        // Without a verified offer, omit Product JSON-LD entirely instead of emitting one with no offers/reviews.
        boolean hasOffer = item.affiliateUrl() != null && item.affiliatePriceFresh() && !item.priceStale()
                && item.purchaseBlockedReason() == null && item.affiliatePriceDate() != null
                && item.price() != null && item.price() > 0;
        if (!hasOffer) {
            return new CatalogSeo(title, description, url, "product", image, null);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("@context", "https://schema.org");
        data.put("@type", "Product");
        data.put("name", item.name());
        data.put("url", url);
        data.put("description", description);
        if (image != null) {
            data.put("image", image);
        }
        Map<String, Object> offers = new LinkedHashMap<>();
        offers.put("@type", "Offer");
        offers.put("price", item.price());
        offers.put("priceCurrency", "KRW");
        offers.put("url", item.affiliateUrl());
        data.put("offers", offers);
        // An HTML parser recognizes a literal script end tag even inside a JSON string.
        String safeJson = MAPPER.writeValueAsString(data)
                .replace("<", "\\u003c")
                .replace(">", "\\u003e")
                .replace("&", "\\u0026");
        return new CatalogSeo(title, description, url, "product", image, safeJson);
    }

    private static boolean validImage(String imageUrl) {
        if (imageUrl == null) {
            return false;
        }
        try {
            URI uri = new URI(imageUrl);
            return "https".equals(uri.getScheme()) && uri.getHost() != null;
        } catch (Exception ex) {
            return false;
        }
    }
}
