package going9.laptopgg.web.view;

import going9.laptopgg.catalog.LaptopDisplayTextPolicy;
import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.pricing.PriceTrend;
import going9.laptopgg.web.LaptopDetailResponse;
import going9.laptopgg.web.dto.request.CommentRequest;
import going9.laptopgg.web.dto.response.CommentResponse;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

public record LaptopDetailPageModel(
        LaptopDetailResponse laptopDetail,
        List<CommentResponse> comments,
        CommentRequest commentRequest,
        PriceTrend priceTrend,
        List<PurposeFitView> purposeFits,
        List<PurposeFitView> recommendedFor,
        List<PurposeFitView> possibleFor,
        List<PurposeFitView> notRecommendedFor,
        List<PurposeFitView> unknownFor,
        Integer cpuTier,
        Integer gpuTier,
        List<String> specIssues,
        List<PublicCatalogCard> sameFamilyConfigurations,
        List<PublicCatalogCard> similarProducts,
        List<String> cautions,
        boolean purchasable,
        String unavailableReason,
        String recommendsUrl,
        String recommendedResultUrl,
        boolean windowsCostSeparate
) {
    public String getDisplayCpu() {
        return LaptopDisplayTextPolicy.cpuLabel(laptopDetail.cpuManufacturer(), laptopDetail.cpu());
    }

    public String getDisplayName() {
        return LaptopDisplayTextPolicy.displayName(laptopDetail.name(), laptopDetail.ramSize(),
                laptopDetail.storageCapacity(), laptopDetail.os());
    }

    public String getAffiliatePriceDateLabel() {
        String raw = laptopDetail.affiliatePriceDate();
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            LocalDate date = LocalDate.parse(raw);
            return date.getMonthValue() + "월 " + date.getDayOfMonth() + "일 확인";
        } catch (DateTimeParseException ex) {
            return raw + " 확인";
        }
    }
}
