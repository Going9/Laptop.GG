package going9.laptopgg.catalog;

import going9.laptopgg.recommendation.OfferStatus;

import java.time.Instant;
import java.util.List;

public record LaptopSpecsView(
        Long id,
        String cpuManufacturer,
        String resolution,
        Integer brightness,
        Integer refreshRate,
        String ramType,
        Boolean ramReplaceable,
        Integer tgp,
        Integer thunderboltCount,
        Integer usbCCount,
        Integer usbACount,
        String sdCard,
        Boolean supportsPdCharging,
        Double batteryCapacity,
        Integer storageSlotCount,
        String modelFamily,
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
