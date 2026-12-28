package going9.laptopgg.ui;

import going9.laptopgg.LaptopGgApplication;
import going9.laptopgg.ai.InterpretedNeeds;
import going9.laptopgg.ai.NeedsInterpreter;
import going9.laptopgg.ai.Source;
import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.Manufacturer;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Priority;
import going9.laptopgg.recommendation.Purpose;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Clock;
import java.util.List;
import java.util.Set;

// Test classpath only: production jars contain neither fixtures nor this entry point.
public final class UiTestServer {
    private UiTestServer() {
    }

    public static void main(String[] args) {
        String adminPasswordHash = System.getenv("UI_TEST_ADMIN_PASSWORD") == null
                ? "" : new BCryptPasswordEncoder().encode(System.getenv("UI_TEST_ADMIN_PASSWORD"));
        new SpringApplicationBuilder(LaptopGgApplication.class, UiFixtureConfiguration.class)
                .run(
                        "--spring.profiles.active=test",
                        "--LAPTOPGG_ADMIN_USERNAME=fixture-admin",
                        "--LAPTOPGG_ADMIN_PASSWORD_HASH=" + adminPasswordHash,
                        "--server.address=127.0.0.1", "--server.port=18080",
                        "--spring.datasource.url=jdbc:h2:mem:laptopgg-ui;MODE=PostgreSQL;DB_CLOSE_ON_EXIT=FALSE",
                        "--spring.datasource.driver-class-name=org.h2.Driver",
                        "--spring.datasource.username=sa", "--spring.datasource.password=",
                        "--spring.jpa.hibernate.ddl-auto=create-drop", "--spring.flyway.enabled=false",
                        "--spring.task.scheduling.enabled=false");
    }

    @TestConfiguration(proxyBeanMethods = false)
    public static class UiFixtureConfiguration {
        @Bean
        @Primary
        public NeedsInterpreter uiNeedsInterpreter(@Qualifier("needsInterpreter") NeedsInterpreter real) {
            return new NeedsInterpreter(null, Clock.systemUTC()) {
                @Override
                public InterpretedNeeds interpret(String text, String clientKey) {
                    InterpretedNeeds fake = fakeAiNeeds(text);
                    return fake != null ? fake : real.interpret(text, clientKey);
                }
            };
        }

        private static InterpretedNeeds fakeAiNeeds(String text) {
            if (text == null || !text.contains("가짜AI:")) {
                return null;
            }
            List<Purpose> also = List.of(Purpose.VIDEO_EDIT, Purpose.LIGHT_GAME);
            if (text.contains("완료")) {
                return new InterpretedNeeds(1_200_000, Purpose.DOCUMENT, also, Carry.DAILY,
                        List.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED,
                        null, null, null, null, null, null, Set.of(), List.of(), Source.AI);
            }
            if (text.contains("예산빼기")) {
                return new InterpretedNeeds(null, Purpose.DOCUMENT, also, Carry.DAILY,
                        List.of(OsChoice.WINDOWS_PREINSTALLED), false, Priority.BALANCED,
                        null, null, null, null, null, null, Set.of(), List.of(), Source.AI);
            }
            if (text.contains("둘빼기")) {
                return new InterpretedNeeds(1_200_000, Purpose.DOCUMENT, also, null,
                        List.of(), false, Priority.BALANCED,
                        null, null, null, null, null, null, Set.of(), List.of(), Source.AI);
            }
            if (text.contains("넷빼기")) {
                return new InterpretedNeeds(null, null, List.of(), null,
                        List.of(), false, Priority.BALANCED,
                        null, null, null, null, null, null, Set.of(), List.of(), Source.AI);
            }
            return null;
        }

        @Bean
        public ApplicationRunner uiFixtures(DataSource dataSource) {
            return args -> {
                try (Connection connection = dataSource.getConnection()) {
                    if (!connection.getMetaData().getURL().startsWith("jdbc:h2:mem:laptopgg-ui")) {
                        throw new IllegalStateException("UI fixtures require the isolated in-memory database.");
                    }
                    try (var schema = connection.createStatement()) {
                        schema.execute("""
                                create table if not exists insight_daily (
                                    event_date date not null,
                                    event varchar(32) not null,
                                    slot varchar(16) not null default '',
                                    laptop_id bigint not null default 0,
                                    purpose varchar(24) not null default '',
                                    budget_band int not null default 0,
                                    carry varchar(16) not null default '',
                                    os_key varchar(48) not null default '',
                                    count bigint not null,
                                    primary key (event_date, event, slot, laptop_id, purpose, budget_band, carry, os_key)
                                )
                                """);
                        schema.execute("""
                                create table if not exists ai_usage (
                                    usage_date date not null,
                                    feature varchar(32) not null,
                                    model varchar(64) not null,
                                    calls int not null default 0,
                                    failures int not null default 0,
                                    input_tokens bigint not null default 0,
                                    cached_input_tokens bigint not null default 0,
                                    output_tokens bigint not null default 0,
                                    cost_micro_usd bigint not null default 0,
                                    primary key (usage_date, feature, model)
                                )
                                """);
                    }
                    String longName = "테스트 노트북 긴 제품명 문서 작업과 이동을 위한 가벼운 모델 2026 한글EnglishLongProductNameWithoutSpaces";
                    for (int id = 1; id <= 26; id++) {
                        boolean missing = id == 26;
                        boolean publicFixture = id >= 4 && id <= 10;
                        String name = id == 1
                                ? longName
                                : id == 4
                                ? "MSI 모던 A16 LE J1M-R7 WIN11 (16GB/512GB)"
                                : id == 5
                                ? "HP 옴니북 7 Aero 13-bg1043AU"
                                : id == 10
                                ? longName + " " + id
                                : String.format("테스트 노트북 %02d", id);
                        if (id == 2 || id == 3) {
                            boolean freedos = id == 2;
                            insert(connection, """
                                    insert into laptop (id, name, manufacturer, image_url, price, cpu, cpu_manufacturer,
                                        os, screen_size, resolution, brightness, refresh_rate, ram_size, ram_type,
                                        is_ram_replaceable, graphics_type, tgp, thunderbolt_count, usbccount, usbacount,
                                        is_supports_pd_charging, battery_capacity, storage_capacity, storage_slot_count,
                                        weight, price_checked_at, affiliate_url, affiliate_active, source_product_url,
                                        offer_status, model_family)
                                    values (?, ?, ?, ?, ?, ?, '인텔', ?, ?, '1920x1200', 300, 60, 16, 'LPDDR5X', false,
                                        'RTX 5060', 0, 1, 2, 1, true, 60.0, 512, 1, ?, current_timestamp, ?, true, ?,
                                        'AVAILABLE', ?)
                                    """, id, freedos ? "MSI 프리도스 게이밍 15" : "HP 빅터스 게이밍 16",
                                    manufacturer(freedos ? "MSI 프리도스 게이밍 15" : "HP 빅터스 게이밍 16"),
                                    "/ui/laptop.svg", freedos ? 700000 : 1050000,
                                    freedos ? "338H" : "N100", freedos ? "freedos" : "Windows 11 Home",
                                    freedos ? 15 : 16, freedos ? 1.7 : 2.2,
                                    "https://link.coupang.com/a/ui-" + id,
                                    "https://www.coupang.com/vp/products/" + (1000 + id) + "?itemId=4&vendorItemId=5",
                                    "UI-FAM-" + id);
                        } else if (publicFixture) {
                            boolean better = id == 5;
                            String cpu = id >= 6 ? "N100" : "338H";
                            String graphics = id >= 6 ? "Intel Graphics" : "Arc B370";
                            int ram = better ? 32 : id >= 6 ? 8 : 16;
                            int storage = better || id == 4 ? 512 : 256;
                            double weight = id == 4 ? 1.2 : id == 5 ? 1.3 : 1.25;
                            String imageUrl = id == 5 ? "" : "/ui/laptop.svg";
                            insert(connection, """
                                    insert into laptop (id, name, manufacturer, image_url, price, cpu, cpu_manufacturer,
                                        os, screen_size, resolution, brightness, refresh_rate, ram_size, ram_type,
                                        is_ram_replaceable, graphics_type, tgp, thunderbolt_count, usbccount, usbacount,
                                        is_supports_pd_charging, battery_capacity, storage_capacity, storage_slot_count,
                                        weight, price_checked_at, affiliate_url, affiliate_active, source_product_url,
                                        offer_status, model_family)
                                    values (?, ?, ?, ?, ?, ?, '인텔', ?, ?, ?, ?, 60, ?, 'LPDDR5X', ?,
                                        ?, 0, 1, 2, 1, true, 55.0, ?, 1, ?, current_timestamp, ?, true, ?,
                                        'AVAILABLE', ?)
                                    """, id, name, manufacturer(name), imageUrl, 800000 + id * 10000,
                                    cpu, "Windows 11 Home", id == 5 ? 16 : 14,
                                    id == 4 ? "2880x1800" : "1920x1200", id == 4 ? 400 : 300,
                                    ram, id != 4 && id != 5, graphics, storage, weight,
                                    "https://link.coupang.com/a/ui-" + id,
                                    "https://www.coupang.com/vp/products/" + (1000 + id) + "?itemId=4&vendorItemId=5",
                                    "UI-FAM-" + id);
                        } else {
                            insert(connection, """
                                    insert into laptop (id, name, manufacturer, image_url, price, cpu, cpu_manufacturer,
                                        os, screen_size, resolution, ram_size, ram_type, graphics_type, weight,
                                        battery_capacity, storage_capacity, price_checked_at, affiliate_active,
                                        offer_status)
                                    values (?, ?, ?, ?, ?, ?, '인텔', ?, ?, ?, ?, 'LPDDR5X', ?, ?, ?, ?, current_timestamp,
                                        false, 'AVAILABLE')
                                    """, id, name, manufacturer(name), missing ? "" : "/ui/laptop.svg",
                                    missing ? null : 800000 + id * 10000, missing ? null : "Core Ultra 5",
                                    missing ? null : "Windows 11", missing ? null : 14,
                                    missing ? null : "1920×1200", missing ? null : 16,
                                    missing ? null : "Intel Graphics", missing ? null : 1.0 + id * 0.01,
                                    missing ? null : 60.0, missing ? null : 512);
                        }
                    }
                    // ids 2..3 are extra public fixtures used only for no-result relaxation proposals
                    // (freedos all-purpose offer and a Windows heavy-game offer over budget).
                    // ids 4..10 are fresh public fixtures:
                    // - default DOCUMENT / 1,500,000 (or budget=150) yields A=4 (840,000원)
                    //   and B=5 (missing image, 32GB/512GB, 850,000원).
                    // - budget=84 (840,000원) yields A=4 only, so the B-absent line is shown.
                    // - budget=10 (100,000원) yields no result.
                    // - id 10 carries a long name for the home recent list.
                    for (int id = 4; id <= 5; id++) {
                        insert(connection, """
                                insert into laptop_spec_evidence (laptop_id, field, "value", source_type, source_url, verified_at)
                                values (?, 'resolution', ?, 'MANUFACTURER', 'https://example.com/ui-spec',
                                    timestamp with time zone '2026-12-20 03:00:00+00')
                                """, id, id == 4 ? "2880x1800" : "1920x1200");
                    }
                    insert(connection, """
                            insert into laptop_spec_evidence (laptop_id, field, "value", source_type, source_url, verified_at)
                            values (4, 'ramReplaceable', 'false', 'MANUFACTURER', 'https://example.com/ui-spec',
                                timestamp with time zone '2026-12-20 03:00:00+00')
                            """);
                    // Fixed visible dates keep directory/detail screenshots reproducible; these stale fixtures
                    // remain public in the directory but are not recommendation candidates.
                    for (int id = 27; id <= 29; id++) {
                        String fixtureName = id == 27
                                ? "레노버 LOQ 15IRX10 83JE01BHKR (16GB/512GB)" : "도감 노트북 " + id;
                        insert(connection, """
                                insert into laptop (id, name, manufacturer, image_url, price, cpu, ram_size,
                                    storage_capacity, price_checked_at, affiliate_active, affiliate_url, offer_status,
                                    source_product_url)
                                values (?, ?, ?, '/ui/laptop.svg', ?, 'Core Ultra 5', 16, 512,
                                    timestamp with time zone '2026-10-01 04:00:00+00', true, ?, 'AVAILABLE', ?)
                                """, id, fixtureName, manufacturer(fixtureName),
                                id == 27 ? 12345000 : 710000 + id * 10000,
                                "https://link.coupang.com/a/fixture-" + id,
                                "https://www.coupang.com/vp/products/" + (2000 + id) + "?itemId=4&vendorItemId=5");
                    }
                    Object[][] history = {
                            {28, "https://link.coupang.com/a/fixture-28", 990000, "2026-09-20 04:00:00+00"},
                            {29, "https://link.coupang.com/a/fixture-29", 1200000, "2026-09-01 04:00:00+00"},
                            {29, "https://link.coupang.com/a/fixture-29", 1100000, "2026-09-10 04:00:00+00"},
                            {29, "https://link.coupang.com/a/fixture-29", 950000, "2026-09-20 04:00:00+00"},
                            {29, "https://link.coupang.com/a/fixture-29", 1000000, "2026-09-28 04:00:00+00"}
                    };
                    for (Object[] row : history) {
                        insert(connection, """
                                insert into laptop_offer_price_history (laptop_id, affiliate_url, price, captured_at)
                                values (?, ?, ?, cast(? as timestamp with time zone))
                                """, row[0], row[1], row[2], row[3]);
                    }
                    insert(connection, """
                            insert into laptop_offer_price_history (laptop_id, affiliate_url, price, captured_at)
                            values (29, 'https://link.coupang.com/a/previous-seller', 500000,
                                timestamp with time zone '2026-08-01 04:00:00+00')
                            """);
                    insert(connection, """
                            insert into instagram_collection (slug,title,post_code,posted_on,product_ids)
                            values ('design-fixture','디자인과 노트북 테스트','Fixture1',date '2026-12-22','28,26,29')
                            """);
                    try (var statement = connection.createStatement()) {
                        statement.executeUpdate(
                                "update laptop set recommendation_reason = '공개하지 않는 내부 추천 메모' where id = 29");
                        statement.executeUpdate("""
                                insert into insight_daily (event_date, event, slot, laptop_id, purpose,
                                    budget_band, carry, os_key, count)
                                values (current_date, 'RESULT_SHOWN', 'A', 4, 'DOCUMENT', 15, 'SOMETIMES',
                                    'WINDOWS_PREINSTALLED', 12),
                                       (current_date, 'BUY_CLICK', 'A', 4, 'DOCUMENT', 15, 'SOMETIMES',
                                    'WINDOWS_PREINSTALLED', 3),
                                       (current_date, 'RESULT_EMPTY', '', 0, 'LIGHT_GAME', 8, 'DAILY',
                                    'WINDOWS_PREINSTALLED', 5)
                                """);
                        statement.executeUpdate("""
                                insert into ai_usage (usage_date, feature, model, calls, failures,
                                    input_tokens, cached_input_tokens, output_tokens, cost_micro_usd)
                                values (current_date, 'NEEDS', 'gpt-6-luna', 4, 0, 800, 0, 240, 1520)
                                """);
                    }
                    try (var statement = connection.createStatement();
                         var result = statement.executeQuery("select count(*) from laptop")) {
                        if (!result.next() || result.getInt(1) != 29) {
                            throw new IllegalStateException("Expected 29 UI fixtures.");
                        }
                    }
                }
            };
        }

        private static String manufacturer(String name) {
            return Manufacturer.fromProductName(name).map(Enum::name).orElse("SAMSUNG");
        }

        private static void insert(Connection connection, String sql, Object... values) throws Exception {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                for (int index = 0; index < values.length; index++) {
                    statement.setObject(index + 1, values[index]);
                }
                statement.executeUpdate();
            }
        }
    }
}
