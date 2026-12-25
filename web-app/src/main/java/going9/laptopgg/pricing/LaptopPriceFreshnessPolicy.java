package going9.laptopgg.pricing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Component
public class LaptopPriceFreshnessPolicy {
    private final Clock clock;
    private final Duration maxAge;

    public LaptopPriceFreshnessPolicy(Clock clock, @Value("${laptopgg.price.max-age:48h}") Duration maxAge) {
        this.clock = clock;
        this.maxAge = maxAge;
    }

    public Instant minimumCheckedAt() {
        return clock.instant().minus(maxAge);
    }

    public Instant now() {
        return clock.instant();
    }

    public Duration maxAge() {
        return maxAge;
    }

    public boolean isFresh(Instant checkedAt) {
        return checkedAt != null && !checkedAt.isBefore(minimumCheckedAt());
    }
}
