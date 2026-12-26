package going9.laptopgg.web.view;

import going9.laptopgg.catalog.LaptopDisplayTextPolicy;
import going9.laptopgg.catalog.PublicCatalogCard;

public record HomeRecentItem(
        Long id,
        String name,
        String imageUrl,
        String specLine,
        Integer visiblePrice,
        String priceDateLabel,
        boolean windowsCostSeparate
) {
    public static HomeRecentItem from(PublicCatalogCard card) {
        String os = LaptopDisplayTextPolicy.humanizeOs(card.os());
        return new HomeRecentItem(
                card.id(),
                ResultShortCopy.displayName(card.name(), card.ramSize(), card.storageCapacity(), os),
                card.imageUrl(),
                card.getCardSpecLine(),
                card.getVisiblePrice(),
                card.getPriceDateLabel(),
                card.isWindowsCostSeparate());
    }
}
