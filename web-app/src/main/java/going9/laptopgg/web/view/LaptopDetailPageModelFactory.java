package going9.laptopgg.web.view;

import going9.laptopgg.advice.NeedsForm;
import going9.laptopgg.catalog.LaptopDetailPageData;
import going9.laptopgg.catalog.LaptopDisplayTextPolicy;
import going9.laptopgg.pricing.PriceTrend;
import going9.laptopgg.recommendation.Fit;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.web.LaptopDetailResponse;
import going9.laptopgg.web.dto.request.CommentRequest;
import going9.laptopgg.web.dto.response.CommentResponse;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Component
public class LaptopDetailPageModelFactory {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    public LaptopDetailPageModel create(Long laptopId, LaptopDetailPageData data,
                                        List<CommentResponse> comments) {
        return create(laptopId, data, comments, null);
    }

    public LaptopDetailPageModel create(Long laptopId, LaptopDetailPageData data,
                                        List<CommentResponse> comments, NeedsForm conditions) {
        LaptopDetailResponse detail = LaptopDetailResponse.from(data.detail());
        List<PurposeFitView> fits = new ArrayList<>();
        List<PurposeFitView> recommended = new ArrayList<>();
        List<PurposeFitView> possible = new ArrayList<>();
        List<PurposeFitView> notRecommended = new ArrayList<>();
        List<PurposeFitView> unknown = new ArrayList<>();
        for (Purpose purpose : Purpose.values()) {
            Fit fit = data.assessment().fits().getOrDefault(purpose, Fit.UNKNOWN);
            PurposeFitView view = PurposeFitView.of(purpose, fit);
            fits.add(view);
            if (fit == Fit.SUFFICIENT) {
                recommended.add(view);
            } else if (fit == Fit.POSSIBLE) {
                possible.add(view);
            } else if (fit == Fit.INSUFFICIENT) {
                notRecommended.add(view);
            } else {
                unknown.add(view);
            }
        }
        List<LaptopDetailPageModel.EvidenceView> evidence = data.evidence().stream()
                .map(row -> new LaptopDetailPageModel.EvidenceView(
                        row.field(),
                        Labels.field(row.field()),
                        Labels.evidenceValue(row.field(), row.value()),
                        row.sourceType(),
                        Labels.sourceType(row.sourceType()),
                        row.sourceUrl(),
                        row.verifiedAt(),
                        row.verifiedAt().atZone(SEOUL).toLocalDate().toString()))
                .toList();
        CommentRequest commentRequest = new CommentRequest();
        commentRequest.setLaptopId(laptopId);
        List<String> cautions = data.generalCautions().stream()
                .map(note -> note.text())
                .toList();
        String blockedReason = detail.purchaseBlockedReason();
        boolean purchasable = detail.affiliateUrl() != null && !detail.affiliateUrl().isBlank()
                && blockedReason == null;
        String unavailableReason = null;
        if (!purchasable) {
            unavailableReason = blockedReason != null
                    ? blockedReason
                    : detail.affiliateManaged()
                            ? "지금은 판매 링크가 없어 구매할 수 없어요."
                            : "쿠팡 판매 링크를 확인하지 못했어요.";
        }
        return new LaptopDetailPageModel(
                detail,
                comments,
                commentRequest,
                PriceTrend.of(data.priceHistory(), data.priceCheckedAt()),
                List.copyOf(fits),
                List.copyOf(recommended),
                List.copyOf(possible),
                List.copyOf(notRecommended),
                List.copyOf(unknown),
                data.assessment().cpuTier(),
                data.assessment().gpuTier(),
                data.assessment().specIssues(),
                data.sameFamilyConfigurations(),
                data.similarProducts(),
                evidence,
                List.copyOf(cautions),
                purchasable,
                unavailableReason,
                conditions == null ? "/check?id=" + laptopId
                        : ConditionUrls.withIdAndConditions("/check", laptopId, conditions),
                conditions == null ? null : ConditionUrls.withConditions("/recommends/result", conditions),
                LaptopDisplayTextPolicy.needsSeparateWindowsCost(detail.os()));
    }
}
