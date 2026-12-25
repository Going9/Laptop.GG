package going9.laptopgg.insight;

import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DemandAnalyzerTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-25T16:30:00Z"), ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 26);

    @Test
    void buildsSortedGapsAndDistributionsWithinTheRequestedWindow() {
        DataSource dataSource = InsightTestDatabase.h2();
        InsightTestDatabase.migrate(dataSource);
        JdbcClient jdbc = JdbcClient.create(dataSource);

        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.RESULT_EMPTY, "check", 0,
                "DOCUMENT", 5, "DAILY", "WINDOWS_PREINSTALLED", 4);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.RESULT_EMPTY, "catalog", 0,
                "DOCUMENT", 5, "DAILY", "WINDOWS_PREINSTALLED", 3);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.RESULT_EMPTY, "check", 0,
                "CODING", 8, "SOMETIMES", "MACOS", 11);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.RESULT_EMPTY, "check", 0,
                "LIGHT_GAME", 3, "HOME", "", 2);
        InsightTestDatabase.insertRow(jdbc, TODAY.minusDays(14), InsightEvent.RESULT_EMPTY, "check", 0,
                "CODING", 8, "SOMETIMES", "MACOS", 99);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.RESULT_SHOWN, "A", 10,
                "DOCUMENT", 5, "DAILY", "WINDOWS_PREINSTALLED", 6);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.RESULT_SHOWN, "B", 11,
                "CODING", 8, "SOMETIMES", "MACOS", 2);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.CHECK_DONE, "check", 0,
                "DOCUMENT", 5, "DAILY", "WINDOWS_PREINSTALLED", 50);

        DemandReport report = new DemandAnalyzer(jdbc, CLOCK).report(14);

        assertThat(report.days()).isEqualTo(14);
        assertThat(report.from()).isEqualTo(LocalDate.of(2026, 12, 13));
        assertThat(report.to()).isEqualTo(TODAY);
        assertThat(report.emptyConditions()).hasSize(3);
        assertThat(report.gaps()).containsExactly(
                new DemandReport.Gap("CODING", 800_000, "SOMETIMES", "MACOS", 11, 11),
                new DemandReport.Gap("DOCUMENT", 500_000, "DAILY", "WINDOWS_PREINSTALLED", 7, 7),
                new DemandReport.Gap("LIGHT_GAME", 300_000, "HOME", "", 2, 2));
        assertThat(report.gaps()).extracting(DemandReport.Gap::priority)
                .containsExactly(11L, 7L, 2L);
        assertThat(report.gaps()).isSortedAccordingTo(
                (left, right) -> Long.compare(right.priority(), left.priority()));

        Map<String, Long> purposes = new LinkedHashMap<>();
        report.purposeDistribution().forEach(row -> purposes.put(row.purpose(), row.count()));
        assertThat(purposes).containsEntry("DOCUMENT", 13L).containsEntry("CODING", 13L);

        Map<Integer, Long> budgets = new LinkedHashMap<>();
        report.budgetDistribution().forEach(row -> budgets.put(row.budgetBand(), row.count()));
        assertThat(budgets).containsEntry(5, 13L).containsEntry(8, 13L);
        assertThat(report.budgetDistribution())
                .anySatisfy(row -> {
                    assertThat(row.budgetBand()).isEqualTo(8);
                    assertThat(row.budgetUpperWon()).isEqualTo(800_000);
                });
    }

    @Test
    void slotConversionReturnsNullRateBelowTwentySamples() {
        DataSource dataSource = InsightTestDatabase.h2();
        InsightTestDatabase.migrate(dataSource);
        JdbcClient jdbc = JdbcClient.create(dataSource);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.RESULT_SHOWN, "A", 0,
                "DOCUMENT", 5, "DAILY", "", 19);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.BUY_CLICK, "A", 10,
                "DOCUMENT", 5, "DAILY", "", 4);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.RESULT_SHOWN, "B", 0,
                "DOCUMENT", 5, "DAILY", "", 20);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.BUY_CLICK, "B", 10,
                "DOCUMENT", 5, "DAILY", "", 5);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.BUY_CLICK, "detail", 10,
                "DOCUMENT", 5, "DAILY", "", 3);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.RESULT_SHOWN, "compare", 0,
                "DOCUMENT", 5, "DAILY", "", 100);

        DemandReport report = new DemandAnalyzer(jdbc, CLOCK).report(1);

        assertThat(report.slotConversion()).extracting(DemandReport.SlotConversion::slot)
                .containsExactly("A", "B", "detail", "compare");
        Map<String, DemandReport.SlotConversion> bySlot = new LinkedHashMap<>();
        report.slotConversion().forEach(row -> bySlot.put(row.slot(), row));
        assertThat(bySlot.get("A")).isEqualTo(
                new DemandReport.SlotConversion("A", 19, 4, null, 19));
        assertThat(bySlot.get("B")).isEqualTo(
                new DemandReport.SlotConversion("B", 20, 5, 0.25, 20));
        assertThat(bySlot.get("detail")).isEqualTo(
                new DemandReport.SlotConversion("detail", 0, 3, null, 0));
        assertThat(bySlot.get("compare").buyClickRate()).isEqualTo(0.0);
        assertThat(bySlot.get("compare").sampleSize()).isEqualTo(100);
    }

    @Test
    void productActivityGroupsDetailViewsAndBuyClicks() {
        DataSource dataSource = InsightTestDatabase.h2();
        InsightTestDatabase.migrate(dataSource);
        JdbcClient jdbc = JdbcClient.create(dataSource);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.DETAIL_VIEW, "detail", 10,
                "", 0, "", "", 30);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.BUY_CLICK, "A", 10,
                "", 0, "", "", 2);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.DETAIL_VIEW, "detail", 20,
                "", 0, "", "", 10);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.BUY_CLICK, "B", 20,
                "", 0, "", "", 5);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.DETAIL_VIEW, "detail", 0,
                "", 0, "", "", 99);
        InsightTestDatabase.insertRow(jdbc, TODAY.minusDays(1), InsightEvent.BUY_CLICK, "A", 10,
                "", 0, "", "", 100);

        DemandReport report = new DemandAnalyzer(jdbc, CLOCK).report(1);

        assertThat(report.products()).containsExactly(
                new DemandReport.ProductActivity(20, 10, 5),
                new DemandReport.ProductActivity(10, 30, 2));
    }

    @Test
    void rejectsDaysOutsideOneToHundredEighty() {
        DataSource dataSource = InsightTestDatabase.h2();
        InsightTestDatabase.migrate(dataSource);
        JdbcClient jdbc = JdbcClient.create(dataSource);
        DemandAnalyzer analyzer = new DemandAnalyzer(jdbc, CLOCK);

        assertThatThrownBy(() -> analyzer.report(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> analyzer.report(181)).isInstanceOf(IllegalArgumentException.class);
        assertThat(analyzer.report(180).days()).isEqualTo(180);
    }
}
