package going9.laptopgg.ui

import going9.laptopgg.LaptopGgApplication
import going9.laptopgg.recommendation.RecommendationUseCase
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import javax.sql.DataSource

// Test classpath only: production jars contain neither fixtures nor this entry point.
fun main() {
    SpringApplicationBuilder(LaptopGgApplication::class.java, UiFixtureConfiguration::class.java)
        .run(
            "--spring.profiles.active=test",
            "--LAPTOPGG_ADMIN_USERNAME=fixture-admin",
            "--LAPTOPGG_ADMIN_PASSWORD_HASH=" + (System.getenv("UI_TEST_ADMIN_PASSWORD")?.let {
                org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode(it)
            } ?: ""),
            "--server.address=127.0.0.1", "--server.port=18080",
            "--spring.datasource.url=jdbc:h2:mem:laptopgg-ui;MODE=PostgreSQL;DB_CLOSE_ON_EXIT=FALSE",
            "--spring.datasource.driver-class-name=org.h2.Driver",
            "--spring.datasource.username=sa", "--spring.datasource.password=",
            "--spring.jpa.hibernate.ddl-auto=create-drop", "--spring.flyway.enabled=false",
            "--spring.task.scheduling.enabled=false",
        )
}

@TestConfiguration(proxyBeanMethods = false)
class UiFixtureConfiguration {
    @Bean
    fun uiFixtures(dataSource: DataSource) = ApplicationRunner {
        dataSource.connection.use { connection ->
            check(connection.metaData.url.startsWith("jdbc:h2:mem:laptopgg-ui"))
            fun insert(sql: String, vararg values: Any?) {
                connection.prepareStatement(sql).use { statement ->
                    values.forEachIndexed { index, value -> statement.setObject(index + 1, value) }
                    statement.executeUpdate()
                }
            }
            for (id in 1..26) {
                val missing = id == 26
                val name = if (id == 1) "테스트 노트북 긴 제품명 문서 작업과 이동을 위한 가벼운 모델 2026 한글EnglishLongProductNameWithoutSpaces" else "테스트 노트북 %02d".format(id)
                insert(
                    """insert into laptop (id, name, image_url, detail_page, price, cpu, cpu_manufacturer,
                        os, screen_size, resolution, ram_size, ram_type, graphics_type, weight, battery_capacity, storage_capacity, price_checked_at, affiliate_active)
                        values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, current_timestamp, false)""",
                    id, name, if (missing) "" else "/ui/laptop.svg", "/laptops/$id",
                    if (missing) null else 800000 + id * 10000, if (missing) null else "Core Ultra 5",
                    "인텔", if (missing) null else "Windows 11", if (missing) null else 14,
                    if (missing) null else "1920×1200", if (missing) null else 16, "LPDDR5X",
                    if (missing) null else "Intel Graphics", if (missing) null else 1.0 + id * 0.01,
                    if (missing) null else 60.0, if (missing) null else 512,
                )
                insert(
                    """insert into laptop_profile (laptop_id, cpu_class, gpu_class, battery_tier, portability_tier,
                        office_score, battery_score, casual_game_score, online_game_score, aaa_game_score, creator_score,
                        cpu_performance_score, low_power_cpu_score, gpu_performance_score, gpu_creator_bonus,
                        portability_score, display_score, ram_score, tgp_score)
                        values (?, 'UNKNOWN', 'UNKNOWN', 'UNKNOWN', 'UNKNOWN', 90, 90, 80, 80, 80, 80, 80, 90, 70, 0, 90, 80, 80, 0)""", id,
                )
                RecommendationUseCase.entries.forEach { useCase ->
                    insert(
                        """insert into recommendation_score (laptop_id, use_case, gate_score, static_score, budget_weight, updated_at)
                            values (?, ?, 95, 75, 0.2, timestamp '2026-01-01 00:00:00')""", id, useCase.name,
                    )
                }
            }
            // Separate fixtures: fixed visible dates keep screenshots reproducible; live-dated
            // recommendation fixtures above retain their existing freshness tests.
            for (id in 27..29) {
                insert("""insert into laptop (id, name, image_url, detail_page, price, cpu, ram_size, storage_capacity,
                        price_checked_at, affiliate_active, affiliate_url)
                    values (?, ?, '/ui/laptop.svg', ?, ?, 'Core Ultra 5', 16, 512,
                        timestamp '2026-10-01 04:00:00', true, ?)""",
                    id, "도감 노트북 $id", "/laptops/$id", 710000 + id * 10000, "https://link.coupang.com/a/fixture-$id")
            }
            for ((id, price, day) in listOf(Triple(28, 990000, "2026-09-20"), Triple(29, 1200000, "2026-09-01"),
                Triple(29, 1100000, "2026-09-10"), Triple(29, 950000, "2026-09-20"), Triple(29, 1000000, "2026-09-28"))) {
                insert("""insert into laptop_offer_price_history (laptop_id, affiliate_url, price, captured_at)
                    values (?, ?, ?, cast(? as timestamp with time zone))""", id, "https://link.coupang.com/a/fixture-$id", price, "$day 04:00:00+00")
            }
            insert("""insert into laptop_offer_price_history (laptop_id, affiliate_url, price, captured_at)
                values (29, 'https://link.coupang.com/a/previous-seller', 500000, timestamp with time zone '2026-08-01 04:00:00+00')""")
            insert("""insert into instagram_collection (slug,title,post_code,posted_on,product_ids)
                values ('design-fixture','디자인과 노트북 테스트','Fixture1',date '2026-12-22','28,26,29')""")
            connection.createStatement().use { statement ->
                statement.executeQuery("select count(*) from laptop").use { result ->
                    check(result.next() && result.getInt(1) == 29)
                }
            }
        }
    }
}
