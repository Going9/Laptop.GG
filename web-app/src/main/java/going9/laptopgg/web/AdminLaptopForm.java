package going9.laptopgg.web;

import going9.laptopgg.catalog.CatalogInput;
import going9.laptopgg.catalog.CatalogLaptop;

public class AdminLaptopForm {
    private String name = "";
    private String affiliateUrl = "";
    private String sourceProductUrl;
    private Integer price;
    private String imageUrl;
    private String cpu;
    private Integer ramSize;
    private Integer storageCapacity;
    private Double weight;
    private String graphicsType;
    private String recommendationReason;
    private Integer screenSize;
    private String os;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAffiliateUrl() {
        return affiliateUrl;
    }

    public void setAffiliateUrl(String affiliateUrl) {
        this.affiliateUrl = affiliateUrl;
    }

    public String getSourceProductUrl() {
        return sourceProductUrl;
    }

    public void setSourceProductUrl(String sourceProductUrl) {
        this.sourceProductUrl = sourceProductUrl;
    }

    public Integer getPrice() {
        return price;
    }

    public void setPrice(Integer price) {
        this.price = price;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getCpu() {
        return cpu;
    }

    public void setCpu(String cpu) {
        this.cpu = cpu;
    }

    public Integer getRamSize() {
        return ramSize;
    }

    public void setRamSize(Integer ramSize) {
        this.ramSize = ramSize;
    }

    public Integer getStorageCapacity() {
        return storageCapacity;
    }

    public void setStorageCapacity(Integer storageCapacity) {
        this.storageCapacity = storageCapacity;
    }

    public Double getWeight() {
        return weight;
    }

    public void setWeight(Double weight) {
        this.weight = weight;
    }

    public String getGraphicsType() {
        return graphicsType;
    }

    public void setGraphicsType(String graphicsType) {
        this.graphicsType = graphicsType;
    }

    public String getRecommendationReason() {
        return recommendationReason;
    }

    public void setRecommendationReason(String recommendationReason) {
        this.recommendationReason = recommendationReason;
    }

    public Integer getScreenSize() {
        return screenSize;
    }

    public void setScreenSize(Integer screenSize) {
        this.screenSize = screenSize;
    }

    public String getOs() {
        return os;
    }

    public void setOs(String os) {
        this.os = os;
    }

    public CatalogInput input() {
        if (price == null) {
            throw new IllegalArgumentException("가격을 입력해 주세요.");
        }
        return new CatalogInput(
                name == null ? "" : name.trim(),
                affiliateUrl == null ? "" : affiliateUrl.trim(),
                price,
                clean(imageUrl),
                clean(cpu),
                ramSize,
                storageCapacity,
                weight,
                clean(graphicsType),
                clean(recommendationReason),
                screenSize,
                clean(os),
                clean(sourceProductUrl));
    }

    public static AdminLaptopForm from(CatalogLaptop row) {
        AdminLaptopForm form = new AdminLaptopForm();
        form.name = row.name();
        form.affiliateUrl = row.affiliateUrl() == null ? "" : row.affiliateUrl();
        form.sourceProductUrl = row.sourceProductUrl();
        form.price = row.price();
        form.imageUrl = row.imageUrl();
        form.cpu = row.cpu();
        form.ramSize = row.ramSize();
        form.storageCapacity = row.storageCapacity();
        form.weight = row.weight();
        form.graphicsType = row.graphicsType();
        form.recommendationReason = row.recommendationReason();
        form.screenSize = row.screenSize();
        form.os = row.os();
        return form;
    }

    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
