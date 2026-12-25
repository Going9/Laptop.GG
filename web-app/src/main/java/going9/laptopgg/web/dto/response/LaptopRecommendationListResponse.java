package going9.laptopgg.web.dto.response;

import java.util.List;

public record LaptopRecommendationListResponse(
        Long id,
        double score,
        String imgLink,
        int price,
        String name,
        String manufacturer,
        Double weight,
        Integer screenSize,
        String cpu,
        String gpu,
        String resolutionLabel,
        List<String> reasons,
        String affiliatePriceDate
) {
}
