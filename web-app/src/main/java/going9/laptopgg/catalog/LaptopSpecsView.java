package going9.laptopgg.catalog;

import going9.laptopgg.recommendation.OfferStatus;

import java.time.Instant;
import java.util.List;

public record LaptopSpecsView(
        Long id,
        String cpuManufacturer,
        String cpu,
        String resolution,
        Integer brightness,
        Integer refreshRate,
        String ramType,
        Boolean ramReplaceable,
        Integer tgp,
        String graphicsType,
        Integer thunderboltCount,
        Integer usbCCount,
        Integer usbACount,
        String sdCard,
        Boolean supportsPdCharging,
        Double batteryCapacity,
        Double weight,
        Integer storageSlotCount,
        String modelFamily,
        String recommendationReason,
        OfferStatus offerStatus,
        String offerStatusNote,
        Instant offerStatusAt,
        List<SpecEvidenceView> evidence
) {
    public record SpecEvidenceView(
            String field,
            String value,
            String sourceType,
            String sourceUrl,
            Instant verifiedAt
    ) {
    }
}
