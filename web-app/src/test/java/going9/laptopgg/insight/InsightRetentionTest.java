package going9.laptopgg.insight;

import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InsightRetentionTest {
    @Test
    void deletesOnlyAggregatesOlderThanFourHundredDays() {
        DataSource dataSource = InsightTestDatabase.h2();
        InsightTestDatabase.migrate(dataSource);
        JdbcClient jdbc = JdbcClient.create(dataSource);
        Clock clock = Clock.fixed(Instant.parse("2026-12-25T16:30:00Z"), ZoneOffset.UTC);
        LocalDate today = LocalDate.of(2026, 12, 26);
        InsightTestDatabase.insertRow(jdbc, today, InsightEvent.RESULT_SHOWN, "A", 1,
                "DOCUMENT", 5, "DAILY", "MACOS", 1);
        InsightTestDatabase.insertRow(jdbc, today.minusDays(399), InsightEvent.RESULT_SHOWN, "A", 1,
                "DOCUMENT", 5, "DAILY", "MACOS", 1);
        InsightTestDatabase.insertRow(jdbc, today.minusDays(400), InsightEvent.RESULT_SHOWN, "A", 1,
                "DOCUMENT", 5, "DAILY", "MACOS", 1);
        InsightTestDatabase.insertRow(jdbc, today.minusDays(401), InsightEvent.RESULT_SHOWN, "A", 1,
                "DOCUMENT", 5, "DAILY", "MACOS", 1);

        InsightRetention retention = new InsightRetention(jdbc, clock);
        int deleted = retention.purgeExpired();

        assertThat(deleted).isEqualTo(1);
        List<LocalDate> remaining = jdbc.sql("select event_date from insight_daily order by event_date")
                .query((rs, rowNum) -> rs.getObject(1, LocalDate.class))
                .list();
        assertThat(remaining).containsExactly(
                today.minusDays(400), today.minusDays(399), today);
        retention.purgeDaily();
        assertThat(jdbc.sql("select count(*) from insight_daily")
                .query((rs, rowNum) -> rs.getLong(1))
                .single()).isEqualTo(3);
    }
}
