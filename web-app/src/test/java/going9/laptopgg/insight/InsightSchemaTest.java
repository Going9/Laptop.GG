package going9.laptopgg.insight;

import javax.sql.DataSource;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class InsightSchemaTest {
    @Test
    void migrationStoresOnlyAggregateColumnsWithoutPersonalData() throws Exception {
        DataSource dataSource = InsightTestDatabase.h2();
        InsightTestDatabase.migrate(dataSource);

        Set<String> columns = new LinkedHashSet<>();
        Set<String> primaryKeyColumns = new LinkedHashSet<>();
        try (Connection connection = dataSource.getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement("""
                    select lower(column_name)
                    from information_schema.columns
                    where lower(table_name) = 'insight_daily'
                    order by ordinal_position
                    """)) {
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        columns.add(rows.getString(1));
                    }
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    select lower(k.column_name)
                    from information_schema.table_constraints c
                    join information_schema.key_column_usage k
                      on c.constraint_name = k.constraint_name
                     and c.table_name = k.table_name
                    where lower(c.table_name) = 'insight_daily'
                      and c.constraint_type = 'PRIMARY KEY'
                    order by k.ordinal_position
                    """)) {
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        primaryKeyColumns.add(rows.getString(1).toLowerCase(Locale.ROOT));
                    }
                }
            }
        }

        assertThat(columns).containsExactly(
                "event_date", "event", "slot", "laptop_id", "purpose",
                "budget_band", "carry", "os_key", "count");
        assertThat(primaryKeyColumns).containsExactly(
                "event_date", "event", "slot", "laptop_id", "purpose",
                "budget_band", "carry", "os_key");
        assertThat(columns)
                .noneMatch(column -> column.contains("ip")
                        || column.contains("cookie")
                        || column.contains("session")
                        || column.contains("account")
                        || column.contains("user")
                        || column.contains("email")
                        || column.contains("agent")
                        || column.contains("address")
                        || column.contains("query")
                        || column.contains("text"));
    }
}
