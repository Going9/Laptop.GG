package going9.laptopgg.insight;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class EventRateLimiterTest {
    @Test
    void allowsThirtyPerMinutePerClientKeyAndResetsInNextWindow() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-25T12:00:00Z"));
        EventRateLimiter limiter = new EventRateLimiter(clock);
        String key = "pseudonymous-key";

        for (int attempt = 0; attempt < 30; attempt++) {
            assertThat(limiter.tryAcquire(key)).isTrue();
        }
        assertThat(limiter.tryAcquire(key)).isFalse();
        assertThat(limiter.tryAcquire("another-key")).isTrue();

        clock.advance(Duration.ofSeconds(30));
        assertThat(limiter.tryAcquire(key)).isFalse();
        clock.advance(Duration.ofSeconds(31));
        assertThat(limiter.tryAcquire(key)).isTrue();
    }

    @Test
    void rejectsBlankKeys() {
        EventRateLimiter limiter = new EventRateLimiter(
                Clock.fixed(Instant.parse("2026-12-25T12:00:00Z"), ZoneOffset.UTC));
        assertThat(limiter.tryAcquire(null)).isFalse();
        assertThat(limiter.tryAcquire("  ")).isFalse();
    }

    private static final class MutableClock extends Clock {
        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
