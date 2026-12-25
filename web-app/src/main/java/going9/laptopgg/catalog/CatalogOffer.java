package going9.laptopgg.catalog;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;

public record CatalogOffer(
        @JsonProperty(required = true) @JsonSetter(nulls = Nulls.FAIL) String affiliateUrl,
        @JsonProperty(required = true) @JsonSetter(nulls = Nulls.FAIL) int price,
        String recommendationReason,
        String sourceProductUrl
) {
    public CatalogOffer(String affiliateUrl, int price) {
        this(affiliateUrl, price, null, null);
    }
}
