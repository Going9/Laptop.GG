package going9.laptopgg.web.view;

import going9.laptopgg.catalog.LaptopDisplayTextPolicy;
import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.pricing.PriceTrend;
import going9.laptopgg.web.LaptopDetailResponse;
import going9.laptopgg.web.dto.request.CommentRequest;
import going9.laptopgg.web.dto.response.CommentResponse;

import java.time.Instant;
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
        List<EvidenceView> evidence,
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

    public record EvidenceView(
            String field,
            String fieldLabel,
            String value,
            String sourceType,
            String sourceTypeLabel,
            String sourceUrl,
            Instant verifiedAt,
            String verifiedDate
    ) {
    }
}
