package going9.laptopgg.ai;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
public class AiUsageStore {
    private final JdbcClient jdbcClient;

    public AiUsageStore(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public long totalCostMicrosBetween(LocalDate start, LocalDate end) {
        return jdbcClient.sql("""
                        SELECT COALESCE(SUM(cost_micro_usd), 0)
                        FROM ai_usage
                        WHERE usage_date >= :startDate AND usage_date <= :endDate
                        """)
                .param("startDate", start)
                .param("endDate", end)
                .query((rs, rowNum) -> rs.getLong(1))
                .single();
    }

    public List<UsageRow> usageByFeatureBetween(LocalDate start, LocalDate end) {
        return jdbcClient.sql("""
                        SELECT feature,
                               COALESCE(SUM(calls), 0),
                               COALESCE(SUM(failures), 0),
                               COALESCE(SUM(input_tokens), 0),
                               COALESCE(SUM(output_tokens), 0),
                               COALESCE(SUM(cost_micro_usd), 0)
                        FROM ai_usage
                        WHERE usage_date >= :startDate AND usage_date <= :endDate
                        GROUP BY feature
                        ORDER BY feature
                        """)
                .param("startDate", start)
                .param("endDate", end)
                .query((rs, rowNum) -> new UsageRow(
                        rs.getString(1),
                        rs.getLong(2),
                        rs.getLong(3),
                        rs.getLong(4),
                        rs.getLong(5),
                        rs.getLong(6)))
                .list();
    }

    public void addUsage(
            LocalDate date,
            String feature,
            String model,
            long calls,
            long failures,
            long inputTokens,
            long cachedInputTokens,
            long outputTokens,
            long costMicroUsd
    ) {
        int updated = updateExisting(date, feature, model, calls, failures, inputTokens,
                cachedInputTokens, outputTokens, costMicroUsd);
        if (updated > 0) {
            return;
        }
        try {
            jdbcClient.sql("""
                            INSERT INTO ai_usage (
                                usage_date, feature, model, calls, failures,
                                input_tokens, cached_input_tokens, output_tokens, cost_micro_usd
                            ) VALUES (
                                :usageDate, :feature, :model, :calls, :failures,
                                :inputTokens, :cachedInputTokens, :outputTokens, :costMicroUsd
                            )
                            """)
                    .param("usageDate", date)
                    .param("feature", feature)
                    .param("model", model)
                    .param("calls", calls)
                    .param("failures", failures)
                    .param("inputTokens", inputTokens)
                    .param("cachedInputTokens", cachedInputTokens)
                    .param("outputTokens", outputTokens)
                    .param("costMicroUsd", costMicroUsd)
                    .update();
        } catch (DuplicateKeyException ex) {
            updateExisting(date, feature, model, calls, failures, inputTokens,
                    cachedInputTokens, outputTokens, costMicroUsd);
        }
    }

    private int updateExisting(
            LocalDate date,
            String feature,
            String model,
            long calls,
            long failures,
            long inputTokens,
            long cachedInputTokens,
            long outputTokens,
            long costMicroUsd
    ) {
        return jdbcClient.sql("""
                        UPDATE ai_usage
                        SET calls = calls + :calls,
                            failures = failures + :failures,
                            input_tokens = input_tokens + :inputTokens,
                            cached_input_tokens = cached_input_tokens + :cachedInputTokens,
                            output_tokens = output_tokens + :outputTokens,
                            cost_micro_usd = cost_micro_usd + :costMicroUsd
                        WHERE usage_date = :usageDate AND feature = :feature AND model = :model
                        """)
                .param("calls", calls)
                .param("failures", failures)
                .param("inputTokens", inputTokens)
                .param("cachedInputTokens", cachedInputTokens)
                .param("outputTokens", outputTokens)
                .param("costMicroUsd", costMicroUsd)
                .param("usageDate", date)
                .param("feature", feature)
                .param("model", model)
                .update();
    }

    public record UsageRow(
            String feature,
            long calls,
            long failures,
            long inputTokens,
            long outputTokens,
            long costMicroUsd
    ) {
        public double costUsd() {
            return costMicroUsd / 1_000_000.0;
        }
    }
}
