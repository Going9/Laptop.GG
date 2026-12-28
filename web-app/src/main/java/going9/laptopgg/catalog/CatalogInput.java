package going9.laptopgg.catalog;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import going9.laptopgg.recommendation.Manufacturer;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record CatalogInput(
        @JsonProperty(required = true) @JsonSetter(nulls = Nulls.FAIL) String name,
        @JsonProperty(required = true) @JsonSetter(nulls = Nulls.FAIL) String affiliateUrl,
        @JsonProperty(required = true) @JsonSetter(nulls = Nulls.FAIL) int price,
        String imageUrl,
        String cpu,
        Integer ramSize,
        Integer storageCapacity,
        Double weight,
        String graphicsType,
        String recommendationReason,
        Integer screenSize,
        String os,
        String sourceProductUrl,
        String manufacturer
) {
    private static final Pattern PRODUCT_ID = Pattern.compile("[1-9][0-9]{0,18}");
    private static final Pattern WWW_PRODUCT_PATH = Pattern.compile("/vp/products/([1-9][0-9]{0,18})/?");
    private static final Pattern MOBILE_PRODUCT_PATH = Pattern.compile("/vm/products/([1-9][0-9]{0,18})/?");

    public CatalogInput(String name, String affiliateUrl, int price) {
        this(name, affiliateUrl, price, null, null, null, null, null, null, null, null, null, null, null);
    }

    public CatalogInput(String name, String affiliateUrl, int price, String imageUrl, String cpu,
                        Integer ramSize, Integer storageCapacity, Double weight, String graphicsType,
                        String recommendationReason, Integer screenSize, String os, String sourceProductUrl) {
        this(name, affiliateUrl, price, imageUrl, cpu, ramSize, storageCapacity, weight, graphicsType,
                recommendationReason, screenSize, os, sourceProductUrl, null);
    }

    public CatalogInput validated() {
        InputText.requireNoControl(name, "제품명");
        InputText.requireNoControl(affiliateUrl, "제휴 링크");
        InputText.requireNoControl(imageUrl, "이미지 주소");
        InputText.requireNoControl(cpu, "CPU");
        InputText.requireNoControl(graphicsType, "그래픽");
        InputText.requireNoControl(recommendationReason, "추천 이유");
        InputText.requireNoControl(os, "운영체제");
        InputText.requireNoControl(sourceProductUrl, "원본 상품 주소");
        InputText.requireNoControl(manufacturer, "제조사");
        String cleanedName = name == null ? "" : name.trim();
        String cleanedAffiliateUrl = affiliateUrl == null ? "" : affiliateUrl.trim();
        CatalogInput cleaned = new CatalogInput(
                cleanedName,
                cleanedAffiliateUrl,
                price,
                clean(imageUrl),
                clean(cpu),
                ramSize,
                storageCapacity,
                weight,
                clean(graphicsType),
                clean(recommendationReason),
                screenSize,
                clean(os),
                canonicalSourceProductUrl(sourceProductUrl),
                clean(manufacturer));

        require(cleaned.name.length() >= 1 && cleaned.name.length() <= 255,
                "제품명은 1~255자로 입력해 주세요.");
        URI link = secureUri(cleaned.affiliateUrl);
        require(cleaned.affiliateUrl.length() <= 2048
                        && link != null
                        && "link.coupang.com".equalsIgnoreCase(link.getHost())
                        && link.getPath() != null
                        && link.getPath().length() > 1,
                "link.coupang.com의 HTTPS 파트너스 링크를 입력해 주세요.");
        if (cleaned.imageUrl != null) {
            validatedCatalogImage(cleaned.imageUrl);
        }
        require(cleaned.price > 0, "가격은 0원보다 커야 합니다.");
        require(cleaned.ramSize == null || (cleaned.ramSize >= 1 && cleaned.ramSize <= 2048),
                "메모리 용량을 확인해 주세요.");
        require(cleaned.storageCapacity == null
                        || (cleaned.storageCapacity >= 1 && cleaned.storageCapacity <= 131072),
                "저장장치 용량을 확인해 주세요.");
        require(cleaned.weight == null || (cleaned.weight > 0 && cleaned.weight <= 20),
                "무게(kg)를 확인해 주세요.");
        require(cleaned.screenSize == null || (cleaned.screenSize >= 1 && cleaned.screenSize <= 30),
                "화면 크기를 확인해 주세요.");
        require(isNullOrAtMost(cleaned.cpu, 255)
                        && isNullOrAtMost(cleaned.graphicsType, 255)
                        && isNullOrAtMost(cleaned.os, 255),
                "사양은 항목별 255자 이하로 입력해 주세요.");
        require(cleaned.recommendationReason == null || cleaned.recommendationReason.length() <= 1000,
                "추천 이유는 1000자 이하로 입력해 주세요.");
        Manufacturer derived = Manufacturer.fromProductName(cleaned.name).orElse(null);
        Manufacturer supplied = null;
        if (cleaned.manufacturer != null) {
            supplied = Manufacturer.fromText(cleaned.manufacturer).orElse(null);
            require(supplied != null, "제조사를 확인할 수 없어요.");
        }
        if (supplied != null && derived != null && supplied != derived) {
            throw new IllegalArgumentException("제품명의 제조사와 입력한 제조사가 일치하지 않아요.");
        }
        Manufacturer resolved = supplied != null ? supplied : derived;
        require(resolved != null, "제조사를 확인할 수 없어요.");
        return new CatalogInput(
                cleaned.name,
                cleaned.affiliateUrl,
                cleaned.price,
                cleaned.imageUrl,
                cleaned.cpu,
                cleaned.ramSize,
                cleaned.storageCapacity,
                cleaned.weight,
                cleaned.graphicsType,
                cleaned.recommendationReason,
                cleaned.screenSize,
                cleaned.os,
                cleaned.sourceProductUrl,
                resolved.name());
    }

    public static String validatedCatalogImage(String value) {
        InputText.requireNoControl(value, "이미지 주소");
        String trimmed = value == null ? "" : value.trim();
        require(trimmed.length() >= 1 && trimmed.length() <= 255 && secureUri(trimmed) != null,
                "이미지 주소는 255자 이하 HTTPS 주소여야 합니다.");
        return trimmed;
    }

    /** Normalize a product address locally; never resolve or open an affiliate redirect. */
    public static String canonicalSourceProductUrl(String value) {
        if (value == null) {
            return null;
        }
        InputText.requireNoControl(value, "원본 상품 주소");
        String raw = value.trim();
        if (raw.isEmpty()) {
            return null;
        }
        String error = "쿠팡 상품 상세 주소를 입력해 주세요. 옵션 번호는 양의 정수여야 합니다.";
        URI uri = secureUri(raw);
        require(uri != null, error);
        require(raw.length() <= 2048, error);
        Pattern pattern = switch (uri.getHost().toLowerCase()) {
            case "www.coupang.com", "coupang.com" -> WWW_PRODUCT_PATH;
            case "m.coupang.com" -> MOBILE_PRODUCT_PATH;
            default -> throw new IllegalArgumentException(error);
        };
        Matcher matcher = pattern.matcher(uri.getRawPath());
        require(matcher.matches(), error);
        String id = matcher.group(1);
        Map<String, String> options = new HashMap<>();
        String rawQuery = uri.getRawQuery();
        if (rawQuery != null) {
            for (String param : rawQuery.split("&", -1)) {
                String key = param.contains("=") ? param.substring(0, param.indexOf('=')) : param;
                if (!"itemId".equals(key) && !"vendorItemId".equals(key)) {
                    continue;
                }
                String number = param.contains("=") ? param.substring(param.indexOf('=') + 1) : "";
                require(PRODUCT_ID.matcher(number).matches() && !options.containsKey(key), error);
                options.put(key, number);
            }
        }
        StringBuilder query = new StringBuilder();
        for (String key : new String[]{"itemId", "vendorItemId"}) {
            String number = options.get(key);
            if (number != null) {
                if (query.length() > 0) {
                    query.append('&');
                }
                query.append(key).append('=').append(number);
            }
        }
        return "https://www.coupang.com/vp/products/" + id
                + (query.length() == 0 ? "" : "?" + query);
    }

    private static URI secureUri(String value) {
        if (value == null) {
            return null;
        }
        try {
            URI uri = new URI(value);
            if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
                    && uri.getRawUserInfo() == null && uri.getPort() == -1
                    && uri.getRawFragment() == null) {
                return uri;
            }
            return null;
        } catch (URISyntaxException ex) {
            return null;
        }
    }

    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean isNullOrAtMost(String value, int max) {
        return value == null || value.length() <= max;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }
}
