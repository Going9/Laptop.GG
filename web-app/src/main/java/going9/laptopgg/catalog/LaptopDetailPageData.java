package going9.laptopgg.catalog;

import going9.laptopgg.pricing.PriceRecord;
import going9.laptopgg.recommendation.Assessment;
import going9.laptopgg.recommendation.Note;

import java.time.Instant;
import java.util.List;

public record LaptopDetailPageData(
        LaptopDetail detail,
        List<PriceRecord> priceHistory,
        Instant priceCheckedAt,
        Assessment assessment,
        List<PublicCatalogCard> sameFamilyConfigurations,
        List<PublicCatalogCard> similarProducts,
        List<Note> generalCautions
) {
    public LaptopDetailPageData {
        generalCautions = generalCautions == null ? List.of() : List.copyOf(generalCautions);
    }
}
