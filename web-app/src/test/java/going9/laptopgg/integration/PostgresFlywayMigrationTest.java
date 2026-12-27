package going9.laptopgg.integration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EnabledIfEnvironmentVariable(named = "POSTGRES_INTEGRATION_TESTS", matches = "true")
class PostgresFlywayMigrationTest {
    private Flyway flyway() {
        return Flyway.configure()
                .dataSource(PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                        PostgresIntegrationDatabase.password())
                .locations("classpath:db/migration")
                .load();
    }

    @Test
    void priceFreshnessMigrationPreservesKnownUtcObservationsAndExpiresUnknownPrices() throws Exception {
        var configuration = Flyway.configure()
                .dataSource(PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                        PostgresIntegrationDatabase.password())
                .locations("classpath:db/migration")
                .cleanDisabled(false);
        Flyway previous = configuration.target("12").load();
        previous.clean();
        previous.migrate();
        try (var connection = DriverManager.getConnection(
                PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                PostgresIntegrationDatabase.password())) {
            try (var statement = connection.createStatement()) {
                statement.execute("""
                        insert into laptop (name,image_url,detail_page,price)
                        values ('Known','https://example.com/known.jpg','https://example.com/known',1000000),
                               ('Unknown','https://example.com/unknown.jpg','https://example.com/unknown',1000000);
                        insert into laptop_price_history(laptop_id,price,captured_at)
                        select id,price,timestamp '2026-10-14 12:00:00' from laptop where name='Known';
                        """);
            }
            configuration.target("latest").load().migrate();
            try (var statement = connection.createStatement()) {
                try (var rows = statement.executeQuery(
                        "select count(*) from laptop where affiliate_active = false and affiliate_url is null "
                                + "and source_product_url is null and recommendation_reason is null")) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getInt(1)).isEqualTo(2);
                }
                try (var rows = statement.executeQuery(
                        "select name,price_checked_at from laptop order by name")) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getTimestamp(2).toInstant()).isEqualTo(java.time.Instant.parse("2026-10-14T12:00:00Z"));
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getTimestamp(2).toInstant()).isEqualTo(java.time.Instant.EPOCH);
                }
            }
        }
    }

    @Test
    void offerPriceHistoryStartsFromEachKnownAffiliatePrice() throws Exception {
        var configuration = Flyway.configure()
                .dataSource(PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                        PostgresIntegrationDatabase.password())
                .locations("classpath:db/migration")
                .cleanDisabled(false);
        Flyway previous = configuration.target("17").load();
        previous.clean();
        previous.migrate();
        try (var connection = DriverManager.getConnection(
                PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                PostgresIntegrationDatabase.password())) {
            try (var statement = connection.createStatement()) {
                statement.execute("""
                        insert into laptop (name,image_url,detail_page,price,price_checked_at,affiliate_url,affiliate_active)
                        values ('Active','/a.svg','/a',1100000,'2026-12-25 04:00:00+00','https://link.coupang.com/a/active',true),
                               ('Stopped','/s.svg','/s',1200000,'2026-12-24 04:00:00+00','https://link.coupang.com/a/stopped',false),
                               ('No price','/n.svg','/n',null,'2026-12-24 04:00:00+00','https://link.coupang.com/a/none',false),
                               ('Danawa','/d.svg','/d',1300000,'2026-12-24 04:00:00+00',null,false);
                        """);
            }
            configuration.target("latest").load().migrate();
            try (var statement = connection.createStatement()) {
                try (var rows = statement.executeQuery("""
                        select l.name, h.price, h.affiliate_url = l.affiliate_url, h.captured_at = l.price_checked_at
                        from laptop_offer_price_history h join laptop l on l.id = h.laptop_id order by l.name
                        """)) {
                    List<List<Object>> seeded = new ArrayList<>();
                    while (rows.next()) {
                        seeded.add(List.of(rows.getString(1), rows.getInt(2), rows.getBoolean(3), rows.getBoolean(4)));
                    }
                    assertThat(seeded).containsExactly(
                            List.of("Active", 1100000, true, true),
                            List.of("Stopped", 1200000, true, true));
                }
            }
        }
    }

    @Test
    void migratingFromV18PreservesLaptopPriceHistoryCommentAndInstagramRows() throws Exception {
        var configuration = Flyway.configure()
                .dataSource(PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                        PostgresIntegrationDatabase.password())
                .locations("classpath:db/migration")
                .cleanDisabled(false);
        Flyway previous = configuration.target("18").load();
        previous.clean();
        previous.migrate();
        try (var connection = DriverManager.getConnection(
                PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                PostgresIntegrationDatabase.password())) {
            try (var statement = connection.createStatement()) {
                statement.execute("""
                        insert into laptop (name,image_url,detail_page,price,price_checked_at,affiliate_url,
                            affiliate_active,recommendation_reason,source_product_url)
                        values ('Preserved laptop','/p.svg','/p',1230000,'2026-12-20 01:02:03+00',
                            'https://link.coupang.com/a/preserved',true,'private memo',
                            'https://www.coupang.com/vp/products/123?itemId=4&vendorItemId=5');
                        insert into laptop_offer_price_history (laptop_id,affiliate_url,price,captured_at)
                        select id, affiliate_url, price, price_checked_at from laptop where name='Preserved laptop';
                        insert into laptop_offer_price_history (laptop_id,affiliate_url,price,captured_at)
                        select id, affiliate_url, 1200000, '2026-12-19 01:02:03+00' from laptop where name='Preserved laptop';
                        insert into laptop_price_history (laptop_id,price,captured_at)
                        select id, price, timestamp '2026-12-18 01:02:03' from laptop where name='Preserved laptop';
                        insert into comment (author,content,pass_word,laptop_id)
                        select 'preserved-author','preserved-content','preserved-hash',id from laptop where name='Preserved laptop';
                        insert into instagram_collection (slug,title,post_code,posted_on,product_ids)
                        select 'preserve-v18','보존 테스트','Preserve1',date '2026-12-21',id::text from laptop where name='Preserved laptop';
                        """);
            }
            List<String> laptopBefore = snapshot(connection,
                    "select name||'|'||coalesce(price::text,'')||'|'||price_checked_at::text||'|'||"
                            + "coalesce(affiliate_url,'')||'|'||affiliate_active::text||'|'||"
                            + "coalesce(recommendation_reason,'')||'|'||coalesce(source_product_url,'') "
                            + "from laptop order by id");
            List<String> offerHistoryBefore = snapshot(connection,
                    "select laptop_id||'|'||affiliate_url||'|'||price||'|'||captured_at::text "
                            + "from laptop_offer_price_history order by id");
            List<String> crawlerHistoryBefore = snapshot(connection,
                    "select laptop_id||'|'||price||'|'||captured_at::text "
                            + "from laptop_price_history order by id");
            List<String> commentsBefore = snapshot(connection,
                    "select laptop_id||'|'||author||'|'||content||'|'||pass_word from comment order by id");
            List<String> instagramBefore = snapshot(connection,
                    "select slug||'|'||title||'|'||post_code||'|'||posted_on::text||'|'||product_ids "
                            + "from instagram_collection order by slug");

            configuration.target("latest").load().migrate();

            assertThat(snapshot(connection,
                    "select name||'|'||coalesce(price::text,'')||'|'||price_checked_at::text||'|'||"
                            + "coalesce(affiliate_url,'')||'|'||affiliate_active::text||'|'||"
                            + "coalesce(recommendation_reason,'')||'|'||coalesce(source_product_url,'') "
                            + "from laptop order by id")).isEqualTo(laptopBefore);
            assertThat(snapshot(connection,
                    "select laptop_id||'|'||affiliate_url||'|'||price||'|'||captured_at::text "
                            + "from laptop_offer_price_history order by id")).isEqualTo(offerHistoryBefore);
            assertThat(snapshot(connection,
                    "select laptop_id||'|'||price||'|'||captured_at::text "
                            + "from laptop_price_history order by id")).isEqualTo(crawlerHistoryBefore);
            assertThat(snapshot(connection,
                    "select laptop_id||'|'||author||'|'||content||'|'||pass_word from comment order by id"))
                    .isEqualTo(commentsBefore);
            assertThat(snapshot(connection,
                    "select slug||'|'||title||'|'||post_code||'|'||posted_on::text||'|'||product_ids "
                            + "from instagram_collection order by slug")).isEqualTo(instagramBefore);
            try (var statement = connection.createStatement();
                 var rows = statement.executeQuery(
                         "select offer_status, offer_status_note, offer_status_at, model_family from laptop")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString(1)).isEqualTo("AVAILABLE");
                assertThat(rows.getString(2)).isNull();
                assertThat(rows.getObject(3)).isNull();
                assertThat(rows.getString(4)).isNull();
            }
        }
    }

    private static List<String> snapshot(java.sql.Connection connection, String sql) throws Exception {
        List<String> rows = new ArrayList<>();
        try (var statement = connection.createStatement(); var result = statement.executeQuery(sql)) {
            while (result.next()) {
                rows.add(result.getString(1));
            }
        }
        return rows;
    }

    @Test
    void flywayMigrationsApplyToAnEmptyPostgresDatabase() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                        PostgresIntegrationDatabase.password())
                .locations("classpath:db/migration")
                .baselineOnMigrate(false)
                .cleanDisabled(false)
                .load();
        flyway.clean();
        flyway.migrate();

        try (var connection = DriverManager.getConnection(
                PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                PostgresIntegrationDatabase.password())) {
            try (var tables = connection.getMetaData().getTables(null, "public", "%", new String[]{"TABLE"})) {
                var tableNames = new java.util.HashSet<String>();
                while (tables.next()) {
                    tableNames.add(tables.getString("TABLE_NAME"));
                }
                assertThat(tableNames).contains(
                        "laptop",
                        "laptop_profile",
                        "laptop_usage",
                        "laptop_price_history",
                        "laptop_spec_evidence",
                        "crawler_run",
                        "recommendation_score");
            }

            try (var statement = connection.prepareStatement("""
                    select column_name
                    from information_schema.columns
                    where table_schema = 'public'
                      and table_name = 'laptop'
                    """)) {
                try (var resultSet = statement.executeQuery()) {
                    var columns = new java.util.HashSet<String>();
                    while (resultSet.next()) {
                        columns.add(resultSet.getString("column_name"));
                    }
                    assertThat(columns).contains(
                            "offer_status", "offer_status_note", "offer_status_at", "model_family");
                }
            }

            try (var statement = connection.prepareStatement("""
                    select column_name
                    from information_schema.columns
                    where table_schema = 'public'
                      and table_name = 'crawler_run'
                    """)) {
                try (var resultSet = statement.executeQuery()) {
                    var columns = new java.util.HashSet<String>();
                    while (resultSet.next()) {
                        columns.add(resultSet.getString("column_name"));
                    }
                    assertThat(columns).contains(
                            "filter_profile", "status", "processed_count", "detail_refresh_count",
                            "price_only_updated_count", "failure_samples", "started_at", "ended_at");
                }
            }

            try (var statement = connection.prepareStatement("""
                    select conname, convalidated
                    from pg_constraint c
                    join pg_class t on t.oid = c.conrelid
                    join pg_namespace n on n.oid = t.relnamespace
                    where n.nspname = 'public'
                      and t.relname = 'laptop'
                      and c.contype = 'c'
                    """)) {
                try (var resultSet = statement.executeQuery()) {
                    Map<String, Boolean> constraints = new LinkedHashMap<>();
                    while (resultSet.next()) {
                        constraints.put(resultSet.getString("conname"), resultSet.getBoolean("convalidated"));
                    }
                    assertThat(constraints).containsKeys(
                            "chk_laptop_name_required",
                            "chk_laptop_image_url_required");
                    assertThat(constraints).doesNotContainKey("chk_laptop_detail_page_required");
                    assertThat(constraints.get("chk_laptop_name_required")).isFalse();
                    assertThat(constraints.get("chk_laptop_image_url_required")).isFalse();
                }
            }

            assertThatThrownBy(() -> {
                try (var statement = connection.prepareStatement("""
                        insert into public.laptop (name, image_url, detail_page)
                        values ('', 'https://example.com/laptop.jpg', 'https://example.com/detail')
                        """)) {
                    statement.executeUpdate();
                }
            }).hasMessageContaining("chk_laptop_name_required");
            assertThatThrownBy(() -> {
                try (var statement = connection.prepareStatement("""
                        insert into public.laptop (name, image_url, detail_page)
                        values ('Valid Laptop', '   ', 'https://example.com/detail')
                        """)) {
                    statement.executeUpdate();
                }
            }).hasMessageContaining("chk_laptop_image_url_required");
            try (var statement = connection.prepareStatement("""
                    select conname, convalidated
                    from pg_constraint c
                    join pg_class t on t.oid = c.conrelid
                    join pg_namespace n on n.oid = t.relnamespace
                    where n.nspname = 'public'
                      and t.relname = 'laptop_usage'
                      and c.contype = 'c'
                    """)) {
                try (var resultSet = statement.executeQuery()) {
                    Map<String, Boolean> constraints = new LinkedHashMap<>();
                    while (resultSet.next()) {
                        constraints.put(resultSet.getString("conname"), resultSet.getBoolean("convalidated"));
                    }
                    assertThat(constraints).containsEntry("chk_laptop_usage_value_required", false);
                }
            }

            long validLaptopId;
            try (var statement = connection.prepareStatement("""
                    insert into public.laptop (name, image_url, detail_page)
                    values ('Valid Laptop', 'https://example.com/laptop.jpg', 'https://example.com/detail')
                    returning id
                    """)) {
                try (var resultSet = statement.executeQuery()) {
                    assertThat(resultSet.next()).isTrue();
                    validLaptopId = resultSet.getLong("id");
                }
            }

            assertThatThrownBy(() -> {
                try (var statement = connection.prepareStatement("""
                        insert into public.laptop_usage (laptop_id, laptop_usage)
                        values (?, ' ')
                        """)) {
                    statement.setLong(1, validLaptopId);
                    statement.executeUpdate();
                }
            }).hasMessageContaining("chk_laptop_usage_value_required");

            try (var statement = connection.prepareStatement("""
                    select column_name
                    from information_schema.columns
                    where table_schema = 'public'
                      and table_name = 'recommendation_score'
                    """)) {
                try (var resultSet = statement.executeQuery()) {
                    var columns = new java.util.HashSet<String>();
                    while (resultSet.next()) {
                        columns.add(resultSet.getString("column_name"));
                    }
                    assertThat(columns).contains(
                            "laptop_id", "use_case", "gate_score", "static_score", "budget_weight", "updated_at");
                }
            }

            try (var statement = connection.prepareStatement("""
                    select column_name
                    from information_schema.columns
                    where table_schema = 'public'
                      and table_name = 'comment'
                      and is_nullable = 'NO'
                    """)) {
                try (var resultSet = statement.executeQuery()) {
                    var columns = new java.util.HashSet<String>();
                    while (resultSet.next()) {
                        columns.add(resultSet.getString("column_name"));
                    }
                    assertThat(columns).contains("id", "author", "content", "pass_word", "laptop_id");
                }
            }

            try (var statement = connection.prepareStatement("""
                    select column_name
                    from information_schema.columns
                    where table_schema = 'public'
                      and table_name = 'comment_invalid_legacy'
                    """)) {
                try (var resultSet = statement.executeQuery()) {
                    var columns = new java.util.HashSet<String>();
                    while (resultSet.next()) {
                        columns.add(resultSet.getString("column_name"));
                    }
                    assertThat(columns).contains("original_comment_id", "reason", "archived_at");
                }
            }
        }
    }

    @Test
    void relaxedDetailPageConstraintAllowsRegistrationWithoutLegacyColumnWhileKeepingIdentityChecks() throws Exception {
        var configuration = Flyway.configure()
                .dataSource(PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                        PostgresIntegrationDatabase.password())
                .locations("classpath:db/migration")
                .cleanDisabled(false);
        Flyway flyway = configuration.load();
        flyway.clean();
        flyway.migrate();

        try (var connection = DriverManager.getConnection(
                PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                PostgresIntegrationDatabase.password())) {
            try (var statement = connection.prepareStatement("""
                    insert into public.laptop (name, image_url)
                    values ('Without detail page', 'https://example.com/laptop.jpg')
                    """)) {
                assertThat(statement.executeUpdate()).isEqualTo(1);
            }
            assertThatThrownBy(() -> {
                try (var statement = connection.prepareStatement("""
                        insert into public.laptop (name, image_url)
                        values ('', 'https://example.com/laptop.jpg')
                        """)) {
                    statement.executeUpdate();
                }
            }).hasMessageContaining("chk_laptop_name_required");
            assertThatThrownBy(() -> {
                try (var statement = connection.prepareStatement("""
                        insert into public.laptop (name, image_url)
                        values ('Missing image', '   ')
                        """)) {
                    statement.executeUpdate();
                }
            }).hasMessageContaining("chk_laptop_image_url_required");
        }
    }
}
