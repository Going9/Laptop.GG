package going9.laptopgg.insight;

import javax.sql.DataSource;
import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Purpose;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

class InsightRecorderTest {
    private static final Clock SEOUL_EVENING_CLOCK = Clock.fixed(
            Instant.parse("2026-12-25T16:30:00Z"), ZoneOffset.UTC);

    @Test
    void incrementsDailyAggregateInSeoulDate() {
        DataSource dataSource = InsightTestDatabase.h2();
        InsightTestDatabase.migrate(dataSource);
        JdbcClient jdbc = JdbcClient.create(dataSource);
        InsightRecorder recorder = new InsightRecorder(jdbc, SEOUL_EVENING_CLOCK);
        Conditions conditions = new Conditions(
                Purpose.DOCUMENT, 1_200_000, Carry.DAILY,
                Set.of(OsChoice.MACOS, OsChoice.WINDOWS_PREINSTALLED));

        recorder.record(InsightEvent.RESULT_EMPTY, "check", 123L, conditions);
        recorder.record(InsightEvent.RESULT_EMPTY, "check", 123L, conditions);

        Row row = jdbc.sql("""
                select event_date, event, slot, laptop_id, purpose, budget_band, carry, os_key, count
                from insight_daily
                """)
                .query((rs, rowNum) -> new Row(
                        rs.getObject("event_date", LocalDate.class),
                        rs.getString("event"),
                        rs.getString("slot"),
                        rs.getLong("laptop_id"),
                        rs.getString("purpose"),
                        rs.getInt("budget_band"),
                        rs.getString("carry"),
                        rs.getString("os_key"),
                        rs.getLong("count")))
                .single();
        assertThat(row).isEqualTo(new Row(
                LocalDate.of(2026, 12, 26), "RESULT_EMPTY", "check", 123L,
                "DOCUMENT", 12, "DAILY", "WINDOWS_PREINSTALLED,MACOS", 2));
    }

    @Test
    void concurrentUpsertsKeepEveryIncrement() throws Exception {
        DataSource dataSource = InsightTestDatabase.h2();
        InsightTestDatabase.migrate(dataSource);
        JdbcClient jdbc = JdbcClient.create(dataSource);
        InsightRecorder recorder = new InsightRecorder(jdbc, SEOUL_EVENING_CLOCK);
        Conditions conditions = new Conditions(Purpose.CODING, 1_000_000, Carry.HOME, Set.of(OsChoice.MACOS));
        int threads = 6;
        int perThread = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int thread = 0; thread < threads; thread++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    for (int index = 0; index < perThread; index++) {
                        recorder.record(InsightEvent.RESULT_SHOWN, "A", 7L, conditions);
                    }
                    return null;
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            for (Future<?> future : futures) {
                future.get(20, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        long rows = jdbc.sql("select count(*) from insight_daily")
                .query((rs, rowNum) -> rs.getLong(1))
                .single();
        long total = jdbc.sql("select count from insight_daily")
                .query((rs, rowNum) -> rs.getLong(1))
                .single();
        assertThat(rows).isEqualTo(1);
        assertThat(total).isEqualTo((long) threads * perThread);
    }

    @Test
    void budgetBandRoundsUpToHundredThousandWonAndCapsAtFiveHundred() {
        assertThat(Conditions.budgetBand(null)).isZero();
        assertThat(Conditions.budgetBand(-1)).isZero();
        assertThat(Conditions.budgetBand(0)).isZero();
        assertThat(Conditions.budgetBand(1)).isEqualTo(1);
        assertThat(Conditions.budgetBand(99_999)).isEqualTo(1);
        assertThat(Conditions.budgetBand(100_000)).isEqualTo(1);
        assertThat(Conditions.budgetBand(100_001)).isEqualTo(2);
        assertThat(Conditions.budgetBand(1_200_000)).isEqualTo(12);
        assertThat(Conditions.budgetBand(49_999_999)).isEqualTo(500);
        assertThat(Conditions.budgetBand(50_000_000)).isEqualTo(500);
        assertThat(Conditions.budgetBand(50_000_001)).isEqualTo(500);
        assertThat(Conditions.budgetBand(Integer.MAX_VALUE)).isEqualTo(500);
        assertThat(new Conditions(Purpose.DOCUMENT, 1_200_001, Carry.DAILY, null).budgetBand()).isEqualTo(13);
        assertThat(new Conditions(
                Purpose.DOCUMENT, null, null,
                Set.of(OsChoice.MACOS, OsChoice.WINDOWS_PREINSTALLED, OsChoice.WINDOWS_SELF_INSTALL)).osKey())
                .hasSizeLessThanOrEqualTo(48)
                .isEqualTo("WINDOWS_PREINSTALLED,WINDOWS_SELF_INSTALL,MACOS");
    }

    @Test
    void storageFailureIsSwallowedAndLaptopCheckFailsClosed() {
        DataSource dataSource = InsightTestDatabase.h2();
        JdbcClient jdbc = JdbcClient.create(dataSource);
        InsightRecorder recorder = new InsightRecorder(jdbc, SEOUL_EVENING_CLOCK);

        assertThatNoException().isThrownBy(() -> recorder.record(
                InsightEvent.BUY_CLICK, "A", 5L,
                new Conditions(Purpose.DOCUMENT, 1_000_000, Carry.DAILY, Set.of())));
        assertThat(recorder.laptopExists(5L)).isFalse();
    }

    @Test
    void laptopExistsReadsCatalogRowsWithoutStoringEventFailure() {
        DataSource dataSource = InsightTestDatabase.h2();
        InsightTestDatabase.migrate(dataSource);
        InsightTestDatabase.createMinimalLaptopTable(dataSource);
        JdbcClient jdbc = JdbcClient.create(dataSource);
        jdbc.sql("insert into laptop (id, name) values (42, 'Fixture')").update();

        InsightRecorder recorder = new InsightRecorder(jdbc, SEOUL_EVENING_CLOCK);
        assertThat(recorder.laptopExists(42L)).isTrue();
        assertThat(recorder.laptopExists(43L)).isFalse();
        assertThat(recorder.laptopExists(0L)).isFalse();
    }

    private record Row(
            LocalDate eventDate,
            String event,
            String slot,
            long laptopId,
            String purpose,
            int budgetBand,
            String carry,
            String osKey,
            long count
    ) {
    }
}
