package going9.laptopgg.advice;

import going9.laptopgg.recommendation.EnginePolicy;
import going9.laptopgg.recommendation.RecommendationEngine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration(proxyBeanMethods = false)
public class RecommendationEngineConfiguration {
    @Bean
    public EnginePolicy recommendationEnginePolicy(
            @Value("${laptopgg.price.max-age:48h}") Duration maxAge,
            @Value("${laptopgg.cost.windows-license-won:}") String windowsLicenseWon) {
        Integer licenseWon = null;
        if (windowsLicenseWon != null && !windowsLicenseWon.isBlank()) {
            try {
                licenseWon = Integer.valueOf(windowsLicenseWon.trim());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException(
                        "laptopgg.cost.windows-license-won must be an integer or empty.", ex);
            }
        }
        return new EnginePolicy(maxAge, licenseWon, 100_000);
    }

    @Bean
    public RecommendationEngine recommendationEngine(EnginePolicy policy) {
        return new RecommendationEngine(policy);
    }
}
