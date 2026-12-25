package going9.laptopgg.catalog;

import java.util.List;
import java.util.Map;

public record LaptopQualityReport(
        List<QualityIssue> issues,
        Map<String, Integer> counts,
        int total
) {
    public record QualityIssue(String code, Long laptopId, String name, String description) {
    }
}
