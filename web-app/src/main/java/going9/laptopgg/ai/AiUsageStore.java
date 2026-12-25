package going9.laptopgg.ai;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Component
public class AiUsageStore {
    private static final String CREATE_TABLE = """
            CREATE TABLE IF NOT EXISTS ai_usage (
                usage_date date NOT NULL,
                feature varchar(32) NOT NULL,
                model varchar(64) NOT NULL,
                calls int NOT NULL DEFAULT 0,
                failures int NOT NULL DEFAULT 0,
                input_tokens bigint NOT NULL DEFAULT 0,
                cached_input_tokens bigint NOT NULL DEFAULT 0,
                output_tokens bigint NOT NULL DEFAULT 0,
                cost_micro_usd bigint NOT NULL DEFAULT 0,
                PRIMARY KEY (usage_date, feature, model)
            )
            """;

    private final JdbcClient jdbcClient;
    private final Clock clock;
    private volatile boolean schemaReady;

    public AiUsageStore(JdbcClient jdbcClient, Clock clock) {
        this.jdbcClient = jdbcClient;
        this.clock = clock;
    }

    public long totalCostMicros(LocalDate date) {
        ensureSchema();
        return jdbcClient.sql("SELECT COALESCE(SUM(cost_micro_usd), 0) FROM ai_usage WHERE usage_date = :date")
                .param("date", date)
                .query((rs, rowNum) -> rs.getLong(1))
                .single();
    }

    public long totalCostMicrosBetween(LocalDate start, LocalDate end) {
        ensureSchema();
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

    public List<UsageRow> usageByFeatureForDate(LocalDate date) {
        ensureSchema();
        return jdbcClient.sql("""
                        SELECT feature,
                               COALESCE(SUM(calls), 0),
                               COALESCE(SUM(failures), 0),
                               COALESCE(SUM(input_tokens), 0),
                               COALESCE(SUM(cached_input_tokens), 0),
                               COALESCE(SUM(output_tokens), 0),
                               COALESCE(SUM(cost_micro_usd), 0)
                        FROM ai_usage
                        WHERE usage_date = :date
                        GROUP BY feature
                        ORDER BY feature
                        """)
                .param("date", date)
                .query((rs, rowNum) -> new UsageRow(
                        rs.getString(1),
                        rs.getLong(2),
                        rs.getLong(3),
                        rs.getLong(4),
                        rs.getLong(5),
                        rs.getLong(6),
                        rs.getLong(7)))
                .list();
    }

    public List<UsageRow> usageByFeatureBetween(LocalDate start, LocalDate end) {
        ensureSchema();
        return jdbcClient.sql("""
                        SELECT feature,
                               COALESCE(SUM(calls), 0),
                               COALESCE(SUM(failures), 0),
                               COALESCE(SUM(input_tokens), 0),
                               COALESCE(SUM(cached_input_tokens), 0),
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
                        rs.getLong(6),
                        rs.getLong(7)))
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
        ensureSchema();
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

    private void ensureSchema() {
        if (schemaReady) {
            return;
        }
        synchronized (this) {
            if (schemaReady) {
                return;
            }
            try {
                jdbcClient.sql("SELECT usage_date FROM ai_usage WHERE 1 = 0")
                        .query((rs, rowNum) -> 1)
                        .list();
            } catch (DataAccessException ex) {
                jdbcClient.sql(CREATE_TABLE).update();
            }
            schemaReady = true;
        }
    }

    public record UsageRow(
            String feature,
            long calls,
            long failures,
            long inputTokens,
            long cachedInputTokens,
            long outputTokens,
            long costMicroUsd
    ) {
    }
}
