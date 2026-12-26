package going9.laptopgg.catalog;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public record PublicCatalogCard(
        Long id,
        String name,
        String imageUrl,
        Integer price,
        String cpu,
        Integer ramSize,
        Integer storageCapacity,
        Instant priceCheckedAt,
        String resolution,
        String cpuManufacturer,
        String os,
        Integer screenSize
) {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    public PublicCatalogCard(Long id, String name, String imageUrl, Integer price, String cpu,
                             Integer ramSize, Integer storageCapacity, Instant priceCheckedAt,
                             String resolution, String cpuManufacturer, String os) {
        this(id, name, imageUrl, price, cpu, ramSize, storageCapacity, priceCheckedAt, resolution,
                cpuManufacturer, os, null);
    }

    public PublicCatalogCard(Long id, String name, String imageUrl, Integer price, String cpu,
                             Integer ramSize, Integer storageCapacity, Instant priceCheckedAt,
                             String resolution, String cpuManufacturer) {
        this(id, name, imageUrl, price, cpu, ramSize, storageCapacity, priceCheckedAt, resolution,
                cpuManufacturer, null, null);
    }

    public PublicCatalogCard(Long id, String name, String imageUrl, Integer price, String cpu,
                             Integer ramSize, Integer storageCapacity, Instant priceCheckedAt,
                             String resolution) {
        this(id, name, imageUrl, price, cpu, ramSize, storageCapacity, priceCheckedAt, resolution,
                null, null, null);
    }

    public PublicCatalogCard(Long id, String name, String imageUrl, Integer price, String cpu,
                             Integer ramSize, Integer storageCapacity, Instant priceCheckedAt) {
        this(id, name, imageUrl, price, cpu, ramSize, storageCapacity, priceCheckedAt, null, null, null, null);
    }

    public String getDisplayName() {
        String bodyLine = LaptopDisplayTextPolicy.humanizeOs(os);
        return LaptopDisplayTextPolicy.displayName(name, ramSize, storageCapacity, bodyLine);
    }

    public boolean isWindowsCostSeparate() {
        return LaptopDisplayTextPolicy.needsSeparateWindowsCost(os);
    }

    public Integer getVisiblePrice() {
        return price != null && price > 0 && priceCheckedAt != null ? price : null;
    }

    public LocalDate getPriceDate() {
        Integer visible = getVisiblePrice();
        return visible == null ? null : priceCheckedAt.atZone(SEOUL).toLocalDate();
    }

    public String getPriceDateText() {
        LocalDate date = getPriceDate();
        return date == null ? null : date.toString();
    }

    public String getPriceDateLabel() {
        LocalDate date = getPriceDate();
        return date == null ? null : date.getMonthValue() + "월 " + date.getDayOfMonth() + "일 확인";
    }

    public String getCardSpecLine() {
        List<String> parts = new ArrayList<>();
        if (screenSize != null) {
            parts.add(screenSize + "형");
        }
        if (ramSize != null) {
            parts.add(ramSize + "GB");
        }
        if (storageCapacity != null) {
            parts.add(storageCapacity + "GB");
        }
        return String.join(" · ", parts);
    }

    public List<String> getSpecs() {
        List<String> specs = new ArrayList<>();
        String displayCpu = LaptopDisplayTextPolicy.cpuLabel(cpuManufacturer, cpu);
        if (displayCpu != null) {
            specs.add(displayCpu);
        }
        if (ramSize != null || storageCapacity != null) {
            List<String> capacity = new ArrayList<>();
            if (ramSize != null) capacity.add(ramSize + "GB");
            if (storageCapacity != null) capacity.add(storageCapacity + "GB");
            specs.add(String.join("/", capacity));
        }
        return specs;
    }

    public List<String> getAccessibleSpecs() {
        List<String> specs = new ArrayList<>();
        String displayCpu = LaptopDisplayTextPolicy.cpuLabel(cpuManufacturer, cpu);
        if (displayCpu != null) {
            specs.add(displayCpu);
        }
        if (ramSize != null) {
            specs.add("RAM " + ramSize + "GB");
        }
        if (storageCapacity != null) {
            specs.add("SSD " + storageCapacity + "GB");
        }
        return specs;
    }
}
