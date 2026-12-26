package going9.laptopgg.catalog;

import org.springframework.stereotype.Component;

@Component("productNameRenderer")
public class ProductNameRenderer {
    public String html(String name) {
        return LaptopDisplayTextPolicy.productNameHtml(name);
    }
}
