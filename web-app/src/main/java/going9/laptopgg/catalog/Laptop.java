package going9.laptopgg.catalog;

import going9.laptopgg.recommendation.OfferStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "laptop")
public class Laptop {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name")
    private String name;

    @Column(name = "image_url")
    private String imageUrl;

    @Column(name = "detail_page")
    private String detailPage;

    @Column(name = "product_code")
    private String productCode;

    @Column(name = "price")
    private Integer price;

    @Column(name = "cpu_manufacturer")
    private String cpuManufacturer;

    @Column(name = "cpu")
    private String cpu;

    @Column(name = "os")
    private String os;

    @Column(name = "screen_size")
    private Integer screenSize;

    @Column(name = "resolution")
    private String resolution;

    @Column(name = "brightness")
    private Integer brightness;

    @Column(name = "refresh_rate")
    private Integer refreshRate;

    @Column(name = "ram_size")
    private Integer ramSize;

    @Column(name = "ram_type")
    private String ramType;

    @Column(name = "is_ram_replaceable")
    private Boolean isRamReplaceable;

    @Column(name = "graphics_type")
    private String graphicsType;

    @Column(name = "tgp")
    private Integer tgp;

    @Column(name = "thunderbolt_count")
    private Integer thunderboltCount;

    @Column(name = "usbccount")
    private Integer usbCCount;

    @Column(name = "usbacount")
    private Integer usbACount;

    @Column(name = "sd_card")
    private String sdCard;

    @Column(name = "is_supports_pd_charging")
    private Boolean isSupportsPdCharging;

    @Column(name = "battery_capacity")
    private Double batteryCapacity;

    @Column(name = "storage_capacity")
    private Integer storageCapacity;

    @Column(name = "storage_slot_count")
    private Integer storageSlotCount;

    @Column(name = "weight")
    private Double weight;

    @Column(name = "last_detailed_crawled_at")
    private LocalDateTime lastDetailedCrawledAt;

    @Column(name = "price_checked_at", nullable = false)
    private Instant priceCheckedAt = Instant.now();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "laptop_usage", joinColumns = @JoinColumn(name = "laptop_id", nullable = false))
    @Column(name = "laptop_usage")
    private List<String> usage = new ArrayList<>();

    @Column(name = "affiliate_url", length = 2048)
    private String affiliateUrl;

    @Column(name = "affiliate_active", nullable = false)
    private boolean affiliateActive;

    @Column(name = "recommendation_reason", length = 1000)
    private String recommendationReason;

    // Only the dedicated display metadata update writes these columns.
    @Column(name = "color_gamut", length = 255, insertable = false, updatable = false)
    private String colorGamut;

    @Column(name = "gamut_source_url", length = 2048, insertable = false, updatable = false)
    private String gamutSourceUrl;

    @Column(name = "delta_e", precision = 7, scale = 4, insertable = false, updatable = false)
    private BigDecimal deltaE;

    @Column(name = "delta_e_qualifier", length = 2, insertable = false, updatable = false)
    private String deltaEQualifier;

    @Column(name = "delta_e_method", length = 255, insertable = false, updatable = false)
    private String deltaEMethod;

    @Column(name = "accuracy_source_url", length = 2048, insertable = false, updatable = false)
    private String accuracySourceUrl;

    @Column(name = "color_evidence_note", length = 1000, insertable = false, updatable = false)
    private String colorEvidenceNote;

    @Column(name = "source_product_url", length = 2048)
    private String sourceProductUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "offer_status", nullable = false, length = 16)
    private OfferStatus offerStatus = OfferStatus.AVAILABLE;

    @Column(name = "offer_status_note", length = 500)
    private String offerStatusNote;

    @Column(name = "offer_status_at")
    private Instant offerStatusAt;

    @Column(name = "model_family", length = 128)
    private String modelFamily;

    public Laptop() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getDetailPage() {
        return detailPage;
    }

    public void setDetailPage(String detailPage) {
        this.detailPage = detailPage;
    }

    public String getProductCode() {
        return productCode;
    }

    public void setProductCode(String productCode) {
        this.productCode = productCode;
    }

    public Integer getPrice() {
        return price;
    }

    public void setPrice(Integer price) {
        this.price = price;
    }

    public String getCpuManufacturer() {
        return cpuManufacturer;
    }

    public void setCpuManufacturer(String cpuManufacturer) {
        this.cpuManufacturer = cpuManufacturer;
    }

    public String getCpu() {
        return cpu;
    }

    public void setCpu(String cpu) {
        this.cpu = cpu;
    }

    public String getOs() {
        return os;
    }

    public void setOs(String os) {
        this.os = os;
    }

    public Integer getScreenSize() {
        return screenSize;
    }

    public void setScreenSize(Integer screenSize) {
        this.screenSize = screenSize;
    }

    public String getResolution() {
        return resolution;
    }

    public void setResolution(String resolution) {
        this.resolution = resolution;
    }

    public Integer getBrightness() {
        return brightness;
    }

    public void setBrightness(Integer brightness) {
        this.brightness = brightness;
    }

    public Integer getRefreshRate() {
        return refreshRate;
    }

    public void setRefreshRate(Integer refreshRate) {
        this.refreshRate = refreshRate;
    }

    public Integer getRamSize() {
        return ramSize;
    }

    public void setRamSize(Integer ramSize) {
        this.ramSize = ramSize;
    }

    public String getRamType() {
        return ramType;
    }

    public void setRamType(String ramType) {
        this.ramType = ramType;
    }

    public Boolean getIsRamReplaceable() {
        return isRamReplaceable;
    }

    public void setIsRamReplaceable(Boolean isRamReplaceable) {
        this.isRamReplaceable = isRamReplaceable;
    }

    public String getGraphicsType() {
        return graphicsType;
    }

    public void setGraphicsType(String graphicsType) {
        this.graphicsType = graphicsType;
    }

    public Integer getTgp() {
        return tgp;
    }

    public void setTgp(Integer tgp) {
        this.tgp = tgp;
    }

    public Integer getThunderboltCount() {
        return thunderboltCount;
    }

    public void setThunderboltCount(Integer thunderboltCount) {
        this.thunderboltCount = thunderboltCount;
    }

    public Integer getUsbCCount() {
        return usbCCount;
    }

    public void setUsbCCount(Integer usbCCount) {
        this.usbCCount = usbCCount;
    }

    public Integer getUsbACount() {
        return usbACount;
    }

    public void setUsbACount(Integer usbACount) {
        this.usbACount = usbACount;
    }

    public String getSdCard() {
        return sdCard;
    }

    public void setSdCard(String sdCard) {
        this.sdCard = sdCard;
    }

    public Boolean getIsSupportsPdCharging() {
        return isSupportsPdCharging;
    }

    public void setIsSupportsPdCharging(Boolean isSupportsPdCharging) {
        this.isSupportsPdCharging = isSupportsPdCharging;
    }

    public Double getBatteryCapacity() {
        return batteryCapacity;
    }

    public void setBatteryCapacity(Double batteryCapacity) {
        this.batteryCapacity = batteryCapacity;
    }

    public Integer getStorageCapacity() {
        return storageCapacity;
    }

    public void setStorageCapacity(Integer storageCapacity) {
        this.storageCapacity = storageCapacity;
    }

    public Integer getStorageSlotCount() {
        return storageSlotCount;
    }

    public void setStorageSlotCount(Integer storageSlotCount) {
        this.storageSlotCount = storageSlotCount;
    }

    public Double getWeight() {
        return weight;
    }

    public void setWeight(Double weight) {
        this.weight = weight;
    }

    public LocalDateTime getLastDetailedCrawledAt() {
        return lastDetailedCrawledAt;
    }

    public void setLastDetailedCrawledAt(LocalDateTime lastDetailedCrawledAt) {
        this.lastDetailedCrawledAt = lastDetailedCrawledAt;
    }

    public Instant getPriceCheckedAt() {
        return priceCheckedAt;
    }

    public void setPriceCheckedAt(Instant priceCheckedAt) {
        this.priceCheckedAt = priceCheckedAt;
    }

    public List<String> getUsage() {
        return usage;
    }

    public void setUsage(List<String> usage) {
        this.usage = usage;
    }

    public String getAffiliateUrl() {
        return affiliateUrl;
    }

    public void setAffiliateUrl(String affiliateUrl) {
        this.affiliateUrl = affiliateUrl;
    }

    public boolean isAffiliateActive() {
        return affiliateActive;
    }

    public void setAffiliateActive(boolean affiliateActive) {
        this.affiliateActive = affiliateActive;
    }

    public String getRecommendationReason() {
        return recommendationReason;
    }

    public void setRecommendationReason(String recommendationReason) {
        this.recommendationReason = recommendationReason;
    }

    public String getColorGamut() {
        return colorGamut;
    }

    public String getGamutSourceUrl() {
        return gamutSourceUrl;
    }

    public BigDecimal getDeltaE() {
        return deltaE;
    }

    public String getDeltaEQualifier() {
        return deltaEQualifier;
    }

    public String getDeltaEMethod() {
        return deltaEMethod;
    }

    public String getAccuracySourceUrl() {
        return accuracySourceUrl;
    }

    public String getColorEvidenceNote() {
        return colorEvidenceNote;
    }

    public String getSourceProductUrl() {
        return sourceProductUrl;
    }

    public void setSourceProductUrl(String sourceProductUrl) {
        this.sourceProductUrl = sourceProductUrl;
    }

    public OfferStatus getOfferStatus() {
        return offerStatus;
    }

    public void setOfferStatus(OfferStatus offerStatus) {
        this.offerStatus = offerStatus;
    }

    public String getOfferStatusNote() {
        return offerStatusNote;
    }

    public void setOfferStatusNote(String offerStatusNote) {
        this.offerStatusNote = offerStatusNote;
    }

    public Instant getOfferStatusAt() {
        return offerStatusAt;
    }

    public void setOfferStatusAt(Instant offerStatusAt) {
        this.offerStatusAt = offerStatusAt;
    }

    public String getModelFamily() {
        return modelFamily;
    }

    public void setModelFamily(String modelFamily) {
        this.modelFamily = modelFamily;
    }

    public DisplayColor displayColor() {
        return new DisplayColor(colorGamut, gamutSourceUrl, deltaE, deltaEQualifier, deltaEMethod,
                accuracySourceUrl, colorEvidenceNote);
    }
}
