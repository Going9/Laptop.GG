package going9.laptopgg.web;

import going9.laptopgg.catalog.ProductNameRenderer;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(annotations = PageController.class)
public class ProductNameViewAdvice {
    private final ProductNameRenderer productNameRenderer;

    public ProductNameViewAdvice(ProductNameRenderer productNameRenderer) {
        this.productNameRenderer = productNameRenderer;
    }

    @ModelAttribute("productNameRenderer")
    public ProductNameRenderer productNameRenderer() {
        return productNameRenderer;
    }
}
