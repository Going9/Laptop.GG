package going9.laptopgg.recommendation;

import java.math.BigInteger;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

public final class AffiliateLinks {
    private static final String PARTNER_HOST = "link.coupang.com";
    private static final String PRODUCT_HOST = "www.coupang.com";

    private AffiliateLinks() {
    }

    public static boolean isPartnerLink(String url) {
        URI uri = parse(url);
        if (uri == null) {
            return false;
        }
        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            return false;
        }
        if (uri.getHost() == null || !PARTNER_HOST.equalsIgnoreCase(uri.getHost())) {
            return false;
        }
        if (uri.getRawUserInfo() != null || uri.getPort() != -1 || uri.getRawFragment() != null) {
            return false;
        }
        String path = uri.getRawPath();
        return path != null && !path.isBlank() && !"/".equals(path);
    }

    public static boolean identifiesOption(String sourceProductUrl) {
        URI uri = parse(sourceProductUrl);
        if (uri == null) {
            return false;
        }
        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            return false;
        }
        if (uri.getHost() == null || !PRODUCT_HOST.equalsIgnoreCase(uri.getHost())) {
            return false;
        }
        if (uri.getRawUserInfo() != null || uri.getPort() != -1) {
            return false;
        }
        String query = uri.getRawQuery();
        if (query == null || query.isEmpty()) {
            return false;
        }
        String itemId = null;
        String vendorItemId = null;
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String key = decode(pair.substring(0, eq));
            String value = decode(pair.substring(eq + 1));
            if ("itemId".equals(key)) {
                itemId = value;
            } else if ("vendorItemId".equals(key)) {
                vendorItemId = value;
            }
        }
        return isPositiveInteger(itemId) && isPositiveInteger(vendorItemId);
    }

    private static URI parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            URI uri = new URI(value.trim());
            return uri.isAbsolute() ? uri : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static String decode(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    private static boolean isPositiveInteger(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return new BigInteger(value).signum() > 0;
    }
}
