package going9.laptopgg.web.view;

import java.util.regex.Pattern;

/** Presentation-only image URL normalization; stored catalog URLs stay unchanged. */
public final class ProductImageUrls {
    private static final Pattern REMOTE_SIZE = Pattern.compile("/thumbnails/remote/\\d+x\\d+(?:ex)?/");
    private static final String REMOTE_640 = "/thumbnails/remote/640x640ex/";

    private ProductImageUrls() {
    }

    public static String upgradeCoupang(String url) {
        if (url == null || url.isBlank() || !url.contains("coupangcdn.com")) {
            return url;
        }
        return REMOTE_SIZE.matcher(url).replaceAll(REMOTE_640);
    }

    public static String resolve(String url) {
        if (url == null || url.isBlank()) {
            return "/image-placeholder.svg";
        }
        return upgradeCoupang(url);
    }
}
