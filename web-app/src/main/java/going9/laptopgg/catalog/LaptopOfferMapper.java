package going9.laptopgg.catalog;

import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.OfferStatus;

public final class LaptopOfferMapper {
    private LaptopOfferMapper() {
    }

    public static LaptopOffer toOffer(Laptop laptop) {
        if (laptop == null) {
            return null;
        }
        if (laptop.getId() == null) {
            throw new IllegalStateException("Persisted laptop id must not be null.");
        }
        OfferStatus status = laptop.getOfferStatus() == null
                ? OfferStatus.AVAILABLE : laptop.getOfferStatus();
        return new LaptopOffer(
                laptop.getId(),
                laptop.getName(),
                laptop.getModelFamily(),
                laptop.getPrice(),
                laptop.getPriceCheckedAt(),
                laptop.getAffiliateUrl(),
                laptop.getSourceProductUrl(),
                laptop.isAffiliateActive(),
                status,
                laptop.getCpuManufacturer(),
                laptop.getCpu(),
                laptop.getGraphicsType(),
                laptop.getTgp(),
                laptop.getOs(),
                laptop.getScreenSize(),
                laptop.getBrightness(),
                laptop.getRamSize(),
                laptop.getIsRamReplaceable(),
                laptop.getStorageCapacity(),
                laptop.getStorageSlotCount(),
                laptop.getWeight(),
                laptop.getBatteryCapacity(),
                laptop.getColorGamut(),
                laptop.getResolution(),
                laptop.getRefreshRate(),
                laptop.getManufacturer(),
                laptop.getIsSupportsPdCharging());
    }
}
