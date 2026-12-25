package going9.laptopgg.recommendation;

import java.time.Duration;
import java.util.Objects;

public record EnginePolicy(Duration priceMaxAge, Integer windowsLicenseWon, int wonPerBenefitPoint) {
    public EnginePolicy {
        Objects.requireNonNull(priceMaxAge, "priceMaxAge");
        if (priceMaxAge.isNegative()) {
            throw new IllegalArgumentException("priceMaxAge must not be negative");
        }
        if (windowsLicenseWon != null && windowsLicenseWon < 0) {
            throw new IllegalArgumentException("windowsLicenseWon must not be negative");
        }
        if (wonPerBenefitPoint < 0) {
            throw new IllegalArgumentException("wonPerBenefitPoint must not be negative");
        }
    }

    public static EnginePolicy defaults() {
        return new EnginePolicy(Duration.ofHours(48), null, 100_000);
    }
}
