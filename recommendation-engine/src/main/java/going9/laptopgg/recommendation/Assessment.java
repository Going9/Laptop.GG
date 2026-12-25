package going9.laptopgg.recommendation;

import java.util.List;
import java.util.Map;

public record Assessment(Map<Purpose, Fit> fits, Integer cpuTier, Integer gpuTier, List<String> specIssues) {
    public Assessment {
        fits = fits == null ? Map.of() : Map.copyOf(fits);
        specIssues = specIssues == null ? List.of() : List.copyOf(specIssues);
    }
}
