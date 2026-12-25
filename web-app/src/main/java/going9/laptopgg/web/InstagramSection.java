package going9.laptopgg.web;

import going9.laptopgg.catalog.PublicCatalogCard;

import java.time.LocalDate;
import java.util.List;

public record InstagramSection(
        String slug,
        String title,
        LocalDate date,
        String postUrl,
        List<PublicCatalogCard> cards
) {
}
