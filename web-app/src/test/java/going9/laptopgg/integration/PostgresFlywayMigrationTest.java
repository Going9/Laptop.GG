package going9.laptopgg.integration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EnabledIfEnvironmentVariable(named = "POSTGRES_INTEGRATION_TESTS", matches = "true")
class PostgresFlywayMigrationTest {
    @Test
    void questionContextMigrationPreservesExistingQuestionsAndNullableContext() throws Exception {
        var configuration = Flyway.configure()
                .dataSource(PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                        PostgresIntegrationDatabase.password())
                .locations("classpath:db/migration").cleanDisabled(false);
        Flyway previous = configuration.target("25").load();
        previous.clean();
        previous.migrate();
        try (var connection = DriverManager.getConnection(PostgresIntegrationDatabase.jdbcUrl(),
                PostgresIntegrationDatabase.username(), PostgresIntegrationDatabase.password());
             var statement = connection.createStatement()) {
            statement.executeUpdate("insert into question(title,content,pass_word) values ('기존 글','본문','hash')");
        }
        configuration.target("26").load().migrate();
        try (var connection = DriverManager.getConnection(PostgresIntegrationDatabase.jdbcUrl(),
                PostgresIntegrationDatabase.username(), PostgresIntegrationDatabase.password());
             var statement = connection.createStatement()) {
            try (var rows = statement.executeQuery("select title,laptop_ids,result_query from question")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString(1)).isEqualTo("기존 글");
                assertThat(rows.getString(2)).isNull();
                assertThat(rows.getString(3)).isNull();
            }
            statement.executeUpdate("update question set laptop_ids='5,4',result_query='category=OFFICE&budget=1500000'");
            assertThatThrownBy(() -> statement.executeUpdate("update question set laptop_ids='" + "1".repeat(65) + "'"))
                    .isInstanceOf(java.sql.SQLException.class);
        }
    }

    @Test
    void questionsMigrationAddsEmptyTablesBoundariesAndCascade() throws Exception {
        var configuration = Flyway.configure()
                .dataSource(PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                        PostgresIntegrationDatabase.password())
                .locations("classpath:db/migration").cleanDisabled(false);
        Flyway previous = configuration.target("24").load();
        previous.clean();
        previous.migrate();
        configuration.target("latest").load().migrate();
        try (var connection = DriverManager.getConnection(PostgresIntegrationDatabase.jdbcUrl(),
                PostgresIntegrationDatabase.username(), PostgresIntegrationDatabase.password());
             var statement = connection.createStatement()) {
            try (var rows = statement.executeQuery("select count(*) from question")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getLong(1)).isZero();
            }
            try (var insert = connection.prepareStatement(
                    "insert into question(title,content,pass_word) values (?,?,?) returning id")) {
                insert.setString(1, "가".repeat(80));
                insert.setString(2, "나".repeat(2000));
                insert.setString(3, "test-hash");
                try (var rows = insert.executeQuery()) {
                    assertThat(rows.next()).isTrue();
                    long id = rows.getLong(1);
                    try (var reply = connection.prepareStatement(
                            "insert into question_reply(question_id,curator,content) values (?,true,?)")) {
                        reply.setLong(1, id);
                        reply.setString(2, "다".repeat(2000));
                        reply.executeUpdate();
                        reply.setString(2, "다".repeat(2001));
                        assertThatThrownBy(reply::executeUpdate).isInstanceOf(java.sql.SQLException.class);
                    }
                    statement.executeUpdate("delete from question where id=" + id);
                }
                insert.setString(1, "가".repeat(81));
                assertThatThrownBy(insert::executeQuery).isInstanceOf(java.sql.SQLException.class);
                insert.setString(1, "제목");
                insert.setString(2, "나".repeat(2001));
                assertThatThrownBy(insert::executeQuery).isInstanceOf(java.sql.SQLException.class);
            }
            try (var rows = statement.executeQuery("select count(*) from question_reply")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getLong(1)).isZero();
            }
            try (var rows = statement.executeQuery("select indexname from pg_indexes where tablename='question_reply'")) {
                List<String> indexes = new ArrayList<>();
                while (rows.next()) indexes.add(rows.getString(1));
                assertThat(indexes).contains("question_reply_question_id_idx");
            }
        }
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
                        values ('LG Known','https://example.com/known.jpg','https://example.com/known',1000000),
                               ('LG Unknown','https://example.com/unknown.jpg','https://example.com/unknown',1000000);
                        insert into laptop_price_history(laptop_id,price,captured_at)
                        select id,price,timestamp '2026-10-14 12:00:00' from laptop where name='LG Known';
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
                        values ('LG Active','/a.svg','/a',1100000,'2026-12-25 04:00:00+00','https://link.coupang.com/a/active',true),
                               ('LG Stopped','/s.svg','/s',1200000,'2026-12-24 04:00:00+00','https://link.coupang.com/a/stopped',false),
                               ('LG No price','/n.svg','/n',null,'2026-12-24 04:00:00+00','https://link.coupang.com/a/none',false),
                               ('LG Danawa','/d.svg','/d',1300000,'2026-12-24 04:00:00+00',null,false);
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
                            List.of("LG Active", 1100000, true, true),
                            List.of("LG Stopped", 1200000, true, true));
                }
            }
        }
    }

    @Test
    void migratingFromV18PreservesLaptopOfferPriceHistoryCommentAndInstagramRows() throws Exception {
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
                        values ('LG Preserved laptop','/p.svg','/p',1230000,'2026-12-20 01:02:03+00',
                            'https://link.coupang.com/a/preserved',true,'private memo',
                            'https://www.coupang.com/vp/products/123?itemId=4&vendorItemId=5');
                        insert into laptop_offer_price_history (laptop_id,affiliate_url,price,captured_at)
                        select id, affiliate_url, price, price_checked_at from laptop where name='LG Preserved laptop';
                        insert into laptop_offer_price_history (laptop_id,affiliate_url,price,captured_at)
                        select id, affiliate_url, 1200000, '2026-12-19 01:02:03+00' from laptop where name='LG Preserved laptop';
                        insert into comment (author,content,pass_word,laptop_id)
                        select 'preserved-author','preserved-content','preserved-hash',id from laptop where name='LG Preserved laptop';
                        insert into instagram_collection (slug,title,post_code,posted_on,product_ids)
                        select 'preserve-v18','보존 테스트','Preserve1',date '2026-12-21',id::text from laptop where name='LG Preserved laptop';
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

    @Test
    void migratingFromV22DropsLegacyObjectsAndPreservesCurrentRows() throws Exception {
        var configuration = Flyway.configure()
                .dataSource(PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                        PostgresIntegrationDatabase.password())
                .locations("classpath:db/migration")
                .cleanDisabled(false);
        Flyway previous = configuration.target("22").load();
        previous.clean();
        previous.migrate();
        try (var connection = DriverManager.getConnection(
                PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                PostgresIntegrationDatabase.password())) {
            assertThat(relationExists(connection, "recommendation_score")).isTrue();
            assertThat(relationExists(connection, "laptop_profile")).isTrue();
            assertThat(relationExists(connection, "laptop_price_history")).isTrue();
            assertThat(relationExists(connection, "laptop_usage")).isTrue();
            assertThat(relationExists(connection, "crawler_run")).isTrue();
            assertThat(relationExists(connection, "comment_invalid_legacy")).isTrue();
            assertThat(relationExists(connection, "idx_laptop_product_code")).isTrue();
            assertThat(relationExists(connection, "idx_laptop_detail_page")).isTrue();
            assertThat(relationExists(connection, "idx_laptop_recommend_price_weight")).isTrue();
            assertThat(relationExists(connection, "idx_laptop_recommend_price_screen")).isTrue();
            try (var statement = connection.createStatement()) {
                statement.execute("""
                        insert into laptop (name,image_url,detail_page,product_code,last_detailed_crawled_at,price,
                            price_checked_at,affiliate_url,affiliate_active,recommendation_reason,source_product_url)
                        values ('LG Preserved laptop','/p.svg','/p','P-1',timestamp '2026-12-19 01:02:03',
                            1230000,'2026-12-20 01:02:03+00','https://link.coupang.com/a/preserved',true,
                            'private memo','https://www.coupang.com/vp/products/123?itemId=4&vendorItemId=5');
                        insert into laptop_offer_price_history (laptop_id,affiliate_url,price,captured_at)
                        select id, affiliate_url, price, price_checked_at from laptop where name='LG Preserved laptop';
                        insert into laptop_offer_price_history (laptop_id,affiliate_url,price,captured_at)
                        select id, affiliate_url, 1200000, '2026-12-19 01:02:03+00' from laptop where name='LG Preserved laptop';
                        insert into comment (author,content,pass_word,laptop_id)
                        select 'preserved-author','preserved-content','preserved-hash',id from laptop where name='LG Preserved laptop';
                        insert into laptop_spec_evidence (laptop_id,field,"value",source_type,source_url,verified_at)
                        select id,'resolution','1920x1200','MANUFACTURER','https://example.com/spec',
                            '2026-12-20 03:00:00+00' from laptop where name='LG Preserved laptop';
                        """);
            }
            List<String> laptopBefore = snapshot(connection,
                    "select id||'|'||name||'|'||coalesce(price::text,'')||'|'||price_checked_at::text||'|'||"
                            + "coalesce(affiliate_url,'')||'|'||affiliate_active::text||'|'||"
                            + "coalesce(recommendation_reason,'')||'|'||coalesce(source_product_url,'') "
                            + "from laptop order by id");
            List<String> offerHistoryBefore = snapshot(connection,
                    "select laptop_id||'|'||affiliate_url||'|'||price||'|'||captured_at::text "
                            + "from laptop_offer_price_history order by id");
            List<String> commentsBefore = snapshot(connection,
                    "select laptop_id||'|'||author||'|'||content||'|'||pass_word from comment order by id");
            List<String> evidenceBefore = snapshot(connection,
                    "select laptop_id||'|'||field||'|'||\"value\"||'|'||source_type||'|'||source_url||'|'||"
                            + "verified_at::text from laptop_spec_evidence order by id");

            configuration.target("latest").load().migrate();

            assertThat(snapshot(connection,
                    "select id||'|'||name||'|'||coalesce(price::text,'')||'|'||price_checked_at::text||'|'||"
                            + "coalesce(affiliate_url,'')||'|'||affiliate_active::text||'|'||"
                            + "coalesce(recommendation_reason,'')||'|'||coalesce(source_product_url,'') "
                            + "from laptop order by id")).isEqualTo(laptopBefore);
            assertThat(snapshot(connection,
                    "select laptop_id||'|'||affiliate_url||'|'||price||'|'||captured_at::text "
                            + "from laptop_offer_price_history order by id")).isEqualTo(offerHistoryBefore);
            assertThat(snapshot(connection,
                    "select laptop_id||'|'||author||'|'||content||'|'||pass_word from comment order by id"))
                    .isEqualTo(commentsBefore);
            assertThat(snapshot(connection,
                    "select laptop_id||'|'||field||'|'||\"value\"||'|'||source_type||'|'||source_url||'|'||"
                            + "verified_at::text from laptop_spec_evidence order by id")).isEqualTo(evidenceBefore);

            assertThat(relationExists(connection, "recommendation_score")).isFalse();
            assertThat(relationExists(connection, "laptop_profile")).isFalse();
            assertThat(relationExists(connection, "laptop_price_history")).isFalse();
            assertThat(relationExists(connection, "laptop_usage")).isFalse();
            assertThat(relationExists(connection, "crawler_run")).isFalse();
            assertThat(relationExists(connection, "comment_invalid_legacy")).isFalse();
            assertThat(relationExists(connection, "idx_laptop_product_code")).isFalse();
            assertThat(relationExists(connection, "idx_laptop_detail_page")).isFalse();
            assertThat(relationExists(connection, "idx_laptop_recommend_price_weight")).isFalse();
            assertThat(relationExists(connection, "idx_laptop_recommend_price_screen")).isFalse();
            assertThat(laptopColumns(connection))
                    .doesNotContain("detail_page", "product_code", "last_detailed_crawled_at");
            for (String kept : List.of(
                    "laptop", "laptop_offer_price_history", "laptop_spec_evidence", "comment",
                    "insight_daily", "ai_usage", "instagram_collection")) {
                assertThat(relationExists(connection, kept)).as(kept).isTrue();
            }
        }
    }


    @Test
    void manufacturerMigrationBackfillsAllSupportedSpellingsAndKeepsExistingValues() throws Exception {
        var configuration = Flyway.configure()
                .dataSource(PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                        PostgresIntegrationDatabase.password())
                .locations("classpath:db/migration")
                .cleanDisabled(false);
        Flyway previous = configuration.target("23").load();
        previous.clean();
        previous.migrate();
        Map<String, String> expected = new LinkedHashMap<>();
        String[][] fixtures = {
                {"삼성 노트북", "SAMSUNG"},
                {"삼성전자 갤럭시북", "SAMSUNG"},
                {"Samsung Galaxy Book", "SAMSUNG"},
                {"samsung book", "SAMSUNG"},
                {"LG 그램", "LG"},
                {"LG전자 그램", "LG"},
                {"lg gram", "LG"},
                {"HP 오멘", "HP"},
                {"hp 노트북", "HP"},
                {"델 노트북", "DELL"},
                {"DELL XPS", "DELL"},
                {"Dell Inspiron", "DELL"},
                {"애플 맥북", "APPLE"},
                {"Apple MacBook", "APPLE"},
                {"APPLE 맥북", "APPLE"},
                {"마이크로소프트 서피스", "MICROSOFT"},
                {"Microsoft Surface", "MICROSOFT"},
                {"레이저 블레이드", "RAZER"},
                {"Razer Blade", "RAZER"},
                {"MSI 모던", "MSI"},
                {"msi 프레스티지", "MSI"},
                {"에이수스 젠북", "ASUS"},
                {"ASUS ROG", "ASUS"},
                {"asus zenbook", "ASUS"},
                {"레노버 씽크패드", "LENOVO"},
                {"Lenovo ThinkPad", "LENOVO"},
                {"lenovo idea", "LENOVO"},
                {"에이서 스위프트", "ACER"},
                {"Acer Swift", "ACER"},
                {"acer aspire", "ACER"},
                {"기가바이트 오라우드", "GIGABYTE"},
                {"Gigabyte Aero", "GIGABYTE"},
                {"gigabyte gaming", "GIGABYTE"}
        };
        try (var connection = DriverManager.getConnection(
                PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                PostgresIntegrationDatabase.password());
             var insert = connection.prepareStatement(
                     "insert into laptop (name,image_url,price) values (?, '/fixture.svg', 1230000)")) {
            for (String[] fixture : fixtures) {
                expected.put(fixture[0], fixture[1]);
                insert.setString(1, fixture[0]);
                insert.addBatch();
            }
            insert.executeBatch();
        }
        configuration.target("latest").load().migrate();
        try (var connection = DriverManager.getConnection(
                PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                PostgresIntegrationDatabase.password())) {
            Map<String, String> actual = new LinkedHashMap<>();
            try (var statement = connection.createStatement();
                 var rows = statement.executeQuery("select name, manufacturer, price, image_url from laptop order by id")) {
                while (rows.next()) {
                    actual.put(rows.getString(1), rows.getString(2));
                    assertThat(rows.getInt(3)).isEqualTo(1230000);
                    assertThat(rows.getString(4)).isEqualTo("/fixture.svg");
                }
            }
            assertThat(actual).isEqualTo(expected);
            try (var statement = connection.createStatement();
                 var rows = statement.executeQuery("""
                         select is_nullable
                         from information_schema.columns
                         where table_schema = 'public' and table_name = 'laptop' and column_name = 'manufacturer'
                         """)) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString(1)).isEqualTo("NO");
            }
        }
    }

    @Test
    void manufacturerMigrationFailsWhenAnyNameCannotBeResolved() throws Exception {
        var configuration = Flyway.configure()
                .dataSource(PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                        PostgresIntegrationDatabase.password())
                .locations("classpath:db/migration")
                .cleanDisabled(false);
        Flyway previous = configuration.target("23").load();
        previous.clean();
        previous.migrate();
        try (var connection = DriverManager.getConnection(
                PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                PostgresIntegrationDatabase.password());
             var statement = connection.createStatement()) {
            statement.execute("""
                    insert into laptop (name,image_url,price)
                    values ('LG Valid', '/v.svg', 1000000), ('MysteryBook 15', '/m.svg', 1000000)
                    """);
        }
        assertThatThrownBy(() -> configuration.target("latest").load().migrate())
                .hasMessageContaining("V24");
        try (var connection = DriverManager.getConnection(
                PostgresIntegrationDatabase.jdbcUrl(), PostgresIntegrationDatabase.username(),
                PostgresIntegrationDatabase.password())) {
            assertThat(laptopColumns(connection)).doesNotContain("manufacturer");
            try (var statement = connection.createStatement();
                 var rows = statement.executeQuery("select count(*) from laptop")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getInt(1)).isEqualTo(2);
            }
        }
    }

    private static List<String> snapshot(Connection connection, String sql) throws Exception {
        List<String> rows = new ArrayList<>();
        try (var statement = connection.createStatement(); var result = statement.executeQuery(sql)) {
            while (result.next()) {
                rows.add(result.getString(1));
            }
        }
        return rows;
    }

    private static boolean relationExists(Connection connection, String name) throws Exception {
        try (var statement = connection.prepareStatement("select to_regclass(?::text) is not null")) {
            statement.setString(1, "public." + name);
            try (var result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                return result.getBoolean(1);
            }
        }
    }

    private static List<String> laptopColumns(Connection connection) throws Exception {
        List<String> columns = new ArrayList<>();
        try (var statement = connection.prepareStatement("""
                select column_name
                from information_schema.columns
                where table_schema = 'public'
                  and table_name = 'laptop'
                """); var result = statement.executeQuery()) {
            while (result.next()) {
                columns.add(result.getString(1));
            }
        }
        return columns;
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
                        "laptop_offer_price_history",
                        "laptop_spec_evidence",
                        "comment",
                        "instagram_collection",
                        "insight_daily",
                        "ai_usage");
                assertThat(tableNames).doesNotContain(
                        "laptop_profile",
                        "laptop_usage",
                        "laptop_price_history",
                        "crawler_run",
                        "recommendation_score",
                        "comment_invalid_legacy");
            }

            assertThat(laptopColumns(connection))
                    .contains("manufacturer", "offer_status", "offer_status_note", "offer_status_at",
                            "model_family", "source_product_url", "price_checked_at")
                    .doesNotContain("detail_page", "product_code", "last_detailed_crawled_at");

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
                        insert into public.laptop (name, manufacturer, image_url)
                        values ('', 'LG', 'https://example.com/laptop.jpg')
                        """)) {
                    statement.executeUpdate();
                }
            }).hasMessageContaining("chk_laptop_name_required");
            assertThatThrownBy(() -> {
                try (var statement = connection.prepareStatement("""
                        insert into public.laptop (name, manufacturer, image_url)
                        values ('Valid Laptop', 'LG', '   ')
                        """)) {
                    statement.executeUpdate();
                }
            }).hasMessageContaining("chk_laptop_image_url_required");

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
                    insert into public.laptop (name, manufacturer, image_url)
                    values ('Without detail page', 'LG', 'https://example.com/laptop.jpg')
                    """)) {
                assertThat(statement.executeUpdate()).isEqualTo(1);
            }
            assertThatThrownBy(() -> {
                try (var statement = connection.prepareStatement("""
                        insert into public.laptop (name, manufacturer, image_url)
                        values ('', 'LG', 'https://example.com/laptop.jpg')
                        """)) {
                    statement.executeUpdate();
                }
            }).hasMessageContaining("chk_laptop_name_required");
            assertThatThrownBy(() -> {
                try (var statement = connection.prepareStatement("""
                        insert into public.laptop (name, manufacturer, image_url)
                        values ('Missing image', 'LG', '   ')
                        """)) {
                    statement.executeUpdate();
                }
            }).hasMessageContaining("chk_laptop_image_url_required");
        }
    }
}
