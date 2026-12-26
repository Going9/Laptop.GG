package going9.laptopgg.web.view;

import org.springframework.stereotype.Component;

@Component("productImageUrl")
public class ProductImageUrlView {
    public String resolve(String url) {
        return ProductImageUrls.resolve(url);
    }

    public String upgrade(String url) {
        return ProductImageUrls.upgradeCoupang(url);
    }
}
