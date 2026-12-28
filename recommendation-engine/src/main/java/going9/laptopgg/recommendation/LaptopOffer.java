package going9.laptopgg.recommendation;

import java.time.Instant;

public record LaptopOffer(
        long id,
        String name,
        String modelFamily,
        Integer priceWon,
        Instant priceCheckedAt,
        String affiliateUrl,
        String sourceProductUrl,
        boolean active,
        OfferStatus offerStatus,
        String cpuManufacturer,
        String cpu,
        String gpu,
        Integer tgpWatt,
        String os,
        Integer screenInch,
        Integer brightnessNit,
        Integer ramGb,
        Boolean ramUpgradeable,
        Integer storageGb,
        Integer storageSlots,
        Double weightKg,
        Double batteryWh,
        String colorGamut,
        String resolution,
        Integer refreshRateHz,
        Manufacturer manufacturer,
        Boolean usbCPd
) {
    public LaptopOffer(
            long id,
            String name,
            String modelFamily,
            Integer priceWon,
            Instant priceCheckedAt,
            String affiliateUrl,
            String sourceProductUrl,
            boolean active,
            OfferStatus offerStatus,
            String cpuManufacturer,
            String cpu,
            String gpu,
            Integer tgpWatt,
            String os,
            Integer screenInch,
            Integer brightnessNit,
            Integer ramGb,
            Boolean ramUpgradeable,
            Integer storageGb,
            Integer storageSlots,
            Double weightKg,
            Double batteryWh,
            String colorGamut,
            String resolution,
            Integer refreshRateHz,
            Manufacturer manufacturer
    ) {
        this(id, name, modelFamily, priceWon, priceCheckedAt, affiliateUrl, sourceProductUrl,
                active, offerStatus, cpuManufacturer, cpu, gpu, tgpWatt, os, screenInch,
                brightnessNit, ramGb, ramUpgradeable, storageGb, storageSlots, weightKg,
                batteryWh, colorGamut, resolution, refreshRateHz, manufacturer, null);
    }

    public Boolean usbC() {
        return usbCPd;
    }
}
