package going9.laptopgg.catalog;

import going9.laptopgg.recommendation.OfferStatus;

import java.time.Instant;

public record CatalogLaptop(
        Long id,
        String name,
        String affiliateUrl,
        Integer price,
        String imageUrl,
        String cpu,
        Integer ramSize,
        Integer storageCapacity,
        Double weight,
        String graphicsType,
        String recommendationReason,
        boolean active,
        Integer screenSize,
        String os,
        DisplayColor displayColor,
        String sourceProductUrl,
        OfferStatus offerStatus,
        String offerStatusNote,
        Instant offerStatusAt,
        String modelFamily,
        String manufacturer
) {
    public CatalogLaptop(
            Long id, String name, String affiliateUrl, Integer price, String imageUrl, String cpu,
            Integer ramSize, Integer storageCapacity, Double weight, String graphicsType,
            String recommendationReason, boolean active, Integer screenSize, String os,
            DisplayColor displayColor, String sourceProductUrl) {
        this(id, name, affiliateUrl, price, imageUrl, cpu, ramSize, storageCapacity, weight,
                graphicsType, recommendationReason, active, screenSize, os, displayColor,
                sourceProductUrl, OfferStatus.AVAILABLE, null, null, null, null);
    }
}
