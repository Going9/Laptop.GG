package going9.laptopgg.insight;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

final class InsightTestDatabase {
    private InsightTestDatabase() {
    }

    static DataSource h2() {
        return h2("insight_" + UUID.randomUUID().toString().replace("-", ""));
    }

    static DataSource h2(String name) {
        return new DriverManagerDataSource(
                "jdbc:h2:mem:" + name
                        + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE;LOCK_TIMEOUT=30000",
                "sa",
                "");
    }

    static void migrate(DataSource dataSource) {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            for (String sql : migrationStatements()) {
                statement.execute(sql);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException(ex);
        }
    }

    static void ensureMigrated(DataSource dataSource) {
        if (tableExists(dataSource, "insight_daily")) {
            return;
        }
        migrate(dataSource);
    }

    static void createMinimalLaptopTable(DataSource dataSource) {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("create table if not exists laptop (id bigint primary key, name varchar(255))");
        } catch (SQLException ex) {
            throw new IllegalStateException(ex);
        }
    }

    static void insertRow(JdbcClient jdbc, LocalDate date, InsightEvent event, String slot, long laptopId,
                          String purpose, int budgetBand, String carry, String osKey, long count) {
        jdbc.sql("""
                insert into insight_daily
                    (event_date, event, slot, laptop_id, purpose, budget_band, carry, os_key, count)
                values
                    (:eventDate, :event, :slot, :laptopId, :purpose, :budgetBand, :carry, :osKey, :count)
                """)
                .param("eventDate", date)
                .param("event", event.name())
                .param("slot", slot)
                .param("laptopId", laptopId)
                .param("purpose", purpose)
                .param("budgetBand", budgetBand)
                .param("carry", carry)
                .param("osKey", osKey)
                .param("count", count)
                .update();
    }

    static long totalCount(JdbcClient jdbc, InsightEvent event) {
        return jdbc.sql("select coalesce(sum(count), 0) from insight_daily where event = :event")
                .param("event", event.name())
                .query((rs, rowNum) -> rs.getLong(1))
                .single();
    }

    private static boolean tableExists(DataSource dataSource, String table) {
        try (Connection connection = dataSource.getConnection();
             ResultSet tables = connection.getMetaData().getTables(null, null, "%", new String[]{"TABLE"})) {
            while (tables.next()) {
                if (table.equals(tables.getString("TABLE_NAME").toLowerCase(Locale.ROOT))) {
                    return true;
                }
            }
            return false;
        } catch (SQLException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static java.util.List<String> migrationStatements() {
        try (InputStream input = InsightTestDatabase.class.getResourceAsStream(
                "/db/migration/V21__insight_events.sql")) {
            if (input == null) {
                throw new IllegalStateException("Missing V21 migration");
            }
            String script = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            StringBuilder withoutComments = new StringBuilder();
            for (String line : script.split("\\R")) {
                if (!line.stripLeading().startsWith("--")) {
                    withoutComments.append(line).append('\n');
                }
            }
            return java.util.Arrays.stream(withoutComments.toString().split(";"))
                    .map(String::trim)
                    .filter(sql -> !sql.isEmpty())
                    .toList();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
