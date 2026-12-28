package going9.laptopgg.insight;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Service
public class DemandAnalyzer {
    public static final int MIN_DAYS = 1;
    public static final int MAX_DAYS = 180;
    public static final int TOP_LIMIT = 20;
    private static final List<String> SLOT_ORDER = List.of("A", "B", "detail", "compare", "question", "check", "catalog");

    private final JdbcClient jdbc;
    private final Clock clock;

    @Autowired
    public DemandAnalyzer(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = Objects.requireNonNull(clock);
    }

    public DemandAnalyzer(JdbcClient jdbc) {
        this(jdbc, Clock.systemUTC());
    }

    public DemandReport report(int days) {
        if (days < MIN_DAYS || days > MAX_DAYS) {
            throw new IllegalArgumentException("days must be between 1 and 180");
        }
        LocalDate to = InsightTime.today(clock);
        LocalDate from = to.minusDays(days - 1L);

        List<DemandReport.EmptyCondition> emptyConditions = emptyConditions(from, to);
        List<DemandReport.PurposeDistribution> purposes = purposeDistribution(from, to);
        List<DemandReport.BudgetDistribution> budgets = budgetDistribution(from, to);
        List<DemandReport.SlotConversion> conversions = slotConversion(from, to);
        List<DemandReport.ProductActivity> products = productActivity(from, to);
        List<DemandReport.Gap> gaps = emptyConditions.stream()
                .map(condition -> new DemandReport.Gap(
                        condition.purpose(),
                        condition.budgetUpperWon(),
                        condition.carry(),
                        condition.os(),
                        condition.count(),
                        condition.count()))
                .toList();
        return new DemandReport(days, from, to, emptyConditions, purposes, budgets, conversions, products, gaps);
    }

    private List<DemandReport.EmptyCondition> emptyConditions(LocalDate from, LocalDate to) {
        return jdbc.sql("""
                select purpose, budget_band, carry, os_key, sum(count) as total
                from insight_daily
                where event = 'RESULT_EMPTY'
                  and event_date between :fromDate and :toDate
                group by purpose, budget_band, carry, os_key
                order by total desc, purpose asc, budget_band asc, carry asc, os_key asc
                limit :limit
                """)
                .param("fromDate", from)
                .param("toDate", to)
                .param("limit", TOP_LIMIT)
                .query((rs, rowNum) -> {
                    int band = rs.getInt("budget_band");
                    return new DemandReport.EmptyCondition(
                            rs.getString("purpose"),
                            band,
                            Conditions.budgetUpperWon(band),
                            rs.getString("carry"),
                            rs.getString("os_key"),
                            rs.getLong("total"));
                })
                .list();
    }

    private List<DemandReport.PurposeDistribution> purposeDistribution(LocalDate from, LocalDate to) {
        return jdbc.sql("""
                select purpose, sum(count) as total
                from insight_daily
                where event in ('RESULT_SHOWN', 'RESULT_EMPTY')
                  and event_date between :fromDate and :toDate
                group by purpose
                order by total desc, purpose asc
                """)
                .param("fromDate", from)
                .param("toDate", to)
                .query((rs, rowNum) -> new DemandReport.PurposeDistribution(
                        rs.getString("purpose"),
                        rs.getLong("total")))
                .list();
    }

    private List<DemandReport.BudgetDistribution> budgetDistribution(LocalDate from, LocalDate to) {
        return jdbc.sql("""
                select budget_band, sum(count) as total
                from insight_daily
                where event in ('RESULT_SHOWN', 'RESULT_EMPTY')
                  and event_date between :fromDate and :toDate
                group by budget_band
                order by total desc, budget_band asc
                """)
                .param("fromDate", from)
                .param("toDate", to)
                .query((rs, rowNum) -> {
                    int band = rs.getInt("budget_band");
                    return new DemandReport.BudgetDistribution(
                            band,
                            Conditions.budgetUpperWon(band),
                            rs.getLong("total"));
                })
                .list();
    }

    private List<DemandReport.SlotConversion> slotConversion(LocalDate from, LocalDate to) {
        List<DemandReport.SlotConversion> rows = new ArrayList<>(jdbc.sql("""
                select slot,
                       sum(case when event = 'RESULT_SHOWN' then count else 0 end) as shown_count,
                       sum(case when event = 'BUY_CLICK' then count else 0 end) as buy_count
                from insight_daily
                where event in ('RESULT_SHOWN', 'BUY_CLICK')
                  and event_date between :fromDate and :toDate
                group by slot
                """)
                .param("fromDate", from)
                .param("toDate", to)
                .query((rs, rowNum) -> {
                    long shown = rs.getLong("shown_count");
                    long buys = rs.getLong("buy_count");
                    Double rate = shown >= DemandReport.MIN_RATIO_SAMPLE
                            ? (double) buys / (double) shown
                            : null;
                    return new DemandReport.SlotConversion(rs.getString("slot"), shown, buys, rate, shown);
                })
                .list());
        rows.sort(Comparator.comparingInt((DemandReport.SlotConversion row) -> slotRank(row.slot()))
                .thenComparing(DemandReport.SlotConversion::slot));
        return rows;
    }

    private static int slotRank(String slot) {
        int index = SLOT_ORDER.indexOf(slot);
        return index < 0 ? Integer.MAX_VALUE : index;
    }

    private List<DemandReport.ProductActivity> productActivity(LocalDate from, LocalDate to) {
        return jdbc.sql("""
                select laptop_id,
                       sum(case when event = 'DETAIL_VIEW' then count else 0 end) as detail_count,
                       sum(case when event = 'BUY_CLICK' then count else 0 end) as buy_count
                from insight_daily
                where event in ('DETAIL_VIEW', 'BUY_CLICK')
                  and laptop_id > 0
                  and event_date between :fromDate and :toDate
                group by laptop_id
                order by buy_count desc, detail_count desc, laptop_id asc
                """)
                .param("fromDate", from)
                .param("toDate", to)
                .query((rs, rowNum) -> new DemandReport.ProductActivity(
                        rs.getLong("laptop_id"),
                        rs.getLong("detail_count"),
                        rs.getLong("buy_count")))
                .list();
    }
}
