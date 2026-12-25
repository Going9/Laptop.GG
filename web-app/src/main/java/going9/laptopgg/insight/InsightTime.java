package going9.laptopgg.insight;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

final class InsightTime {
    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private InsightTime() {
    }

    static LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(SEOUL));
    }
}
