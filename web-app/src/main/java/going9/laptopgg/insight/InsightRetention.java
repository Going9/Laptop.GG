package going9.laptopgg.insight;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

@Component
public class InsightRetention {
    public static final int RETENTION_DAYS = 400;

    private final JdbcClient jdbc;
    private final Clock clock;

    public InsightRetention(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Scheduled(cron = "0 0 4 * * *", zone = "Asia/Seoul")
    public void purgeDaily() {
        purgeExpired();
    }

    public int purgeExpired() {
        LocalDate cutoff = InsightTime.today(clock).minusDays(RETENTION_DAYS);
        return jdbc.sql("delete from insight_daily where event_date < :cutoff")
                .param("cutoff", cutoff)
                .update();
    }
}
