package going9.laptopgg.catalog;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;

public record CatalogSource(
        @JsonProperty(required = true) @JsonSetter(nulls = Nulls.FAIL) String sourceProductUrl
) {
}
