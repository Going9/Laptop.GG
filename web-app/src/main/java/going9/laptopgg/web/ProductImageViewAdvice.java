package going9.laptopgg.web;

import going9.laptopgg.web.view.ProductImageUrlView;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(annotations = PageController.class)
public class ProductImageViewAdvice {
    private final ProductImageUrlView productImageUrl;

    public ProductImageViewAdvice(ProductImageUrlView productImageUrl) {
        this.productImageUrl = productImageUrl;
    }

    @ModelAttribute("productImageUrl")
    public ProductImageUrlView productImageUrl() {
        return productImageUrl;
    }
}
