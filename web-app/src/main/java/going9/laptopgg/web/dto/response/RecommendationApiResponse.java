package going9.laptopgg.web.dto.response;

import java.util.List;
import java.util.Map;

public record RecommendationApiResponse(
        int budgetWon,
        String primaryPurpose,
        List<RecommendationApiPick> recommendations,
        List<ExclusionResponse> excluded,
        List<RelaxationResponse> relaxations,
        RelaxationResponse cheaperTradeoff
) {
    public record RecommendationApiPick(
            long id,
            String name,
            String modelFamily,
            int priceWon,
            long totalCostWon,
            boolean windowsCostUnknown,
            String primaryFit,
            Map<String, String> fits,
            double score,
            List<NoteResponse> reasons,
            List<NoteResponse> cautions,
            List<NoteResponse> unknowns,
            List<DifferenceResponse> differences,
            String affiliateUrl
    ) {
    }

    public record NoteResponse(String code, String text) {
    }

    public record DifferenceResponse(String field, String baseValue, String otherValue, String direction,
                                     String text) {
    }

    public record ExclusionResponse(String code, int count) {
    }

    public record RelaxationResponse(String kind, String value, long exampleLaptopId,
                                     long exampleTotalCostWon, String resultUrl) {
    }
}
