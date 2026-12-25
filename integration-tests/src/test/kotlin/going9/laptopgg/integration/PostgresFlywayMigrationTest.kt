package going9.laptopgg.integration

import going9.laptopgg.integration.support.PostgresIntegrationDatabase
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import java.sql.DriverManager

@EnabledIfEnvironmentVariable(named = "POSTGRES_INTEGRATION_TESTS", matches = "true")
class PostgresFlywayMigrationTest {
    @Test
    fun `price freshness migration preserves known UTC observations and expires unknown prices`() {
        val configuration = Flyway.configure()
            .dataSource(PostgresIntegrationDatabase.jdbcUrl, PostgresIntegrationDatabase.username, PostgresIntegrationDatabase.password)
            .locations("classpath:db/migration")
            .cleanDisabled(false)
        val previous = configuration.target("12").load()
        previous.clean()
        previous.migrate()
        DriverManager.getConnection(PostgresIntegrationDatabase.jdbcUrl, PostgresIntegrationDatabase.username, PostgresIntegrationDatabase.password).use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("""
                    insert into laptop (name,image_url,detail_page,price)
                    values ('Known','https://example.com/known.jpg','https://example.com/known',1000000),
                           ('Unknown','https://example.com/unknown.jpg','https://example.com/unknown',1000000);
                    insert into laptop_price_history(laptop_id,price,captured_at)
                    select id,price,timestamp '2026-10-14 12:00:00' from laptop where name='Known';
                """.trimIndent())
            }
            configuration.target("latest").load().migrate()
            connection.createStatement().use { statement ->
                statement.executeQuery("select count(*) from laptop where affiliate_active = false and affiliate_url is null and source_product_url is null and recommendation_reason is null").use { rows ->
                    rows.next()
                    assertThat(rows.getInt(1)).isEqualTo(2)
                }
                statement.executeQuery("select name,price_checked_at from laptop order by name").use { rows ->
                    assertThat(rows.next()).isTrue()
                    assertThat(rows.getTimestamp(2).toInstant()).isEqualTo(java.time.Instant.parse("2026-10-14T12:00:00Z"))
                    assertThat(rows.next()).isTrue()
                    assertThat(rows.getTimestamp(2).toInstant()).isEqualTo(java.time.Instant.EPOCH)
                }
            }
        }
    }

    @Test
    fun `offer price history starts from each known affiliate price`() {
        val configuration = Flyway.configure()
            .dataSource(PostgresIntegrationDatabase.jdbcUrl, PostgresIntegrationDatabase.username, PostgresIntegrationDatabase.password)
            .locations("classpath:db/migration")
            .cleanDisabled(false)
        val previous = configuration.target("17").load()
        previous.clean()
        previous.migrate()
        DriverManager.getConnection(PostgresIntegrationDatabase.jdbcUrl, PostgresIntegrationDatabase.username, PostgresIntegrationDatabase.password).use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("""
                    insert into laptop (name,image_url,detail_page,price,price_checked_at,affiliate_url,affiliate_active)
                    values ('Active','/a.svg','/a',1100000,'2026-12-25 04:00:00+00','https://link.coupang.com/a/active',true),
                           ('Stopped','/s.svg','/s',1200000,'2026-12-24 04:00:00+00','https://link.coupang.com/a/stopped',false),
                           ('No price','/n.svg','/n',null,'2026-12-24 04:00:00+00','https://link.coupang.com/a/none',false),
                           ('Danawa','/d.svg','/d',1300000,'2026-12-24 04:00:00+00',null,false);
                """.trimIndent())
            }
            configuration.target("latest").load().migrate()
            connection.createStatement().use { statement ->
                statement.executeQuery("""select l.name, h.price, h.affiliate_url = l.affiliate_url, h.captured_at = l.price_checked_at
                    from laptop_offer_price_history h join laptop l on l.id = h.laptop_id order by l.name""").use { rows ->
                    val seeded = generateSequence { if (rows.next()) listOf(rows.getString(1), rows.getInt(2), rows.getBoolean(3), rows.getBoolean(4)) else null }.toList()
                    assertThat(seeded).containsExactly(listOf("Active", 1100000, true, true), listOf("Stopped", 1200000, true, true))
                }
            }
        }
    }

    @Test
    fun `flyway migrations apply to an empty postgres database`() {
        val flyway = Flyway.configure()
            .dataSource(
                PostgresIntegrationDatabase.jdbcUrl,
                PostgresIntegrationDatabase.username,
                PostgresIntegrationDatabase.password,
            )
            .locations("classpath:db/migration")
            .baselineOnMigrate(false)
            .cleanDisabled(false)
            .load()

        flyway.clean()
        flyway.migrate()

        DriverManager.getConnection(
            PostgresIntegrationDatabase.jdbcUrl,
            PostgresIntegrationDatabase.username,
            PostgresIntegrationDatabase.password,
        ).use { connection ->
            val tableNames = connection.metaData.getTables(null, "public", "%", arrayOf("TABLE")).use { tables ->
                generateSequence {
                    if (tables.next()) tables.getString("TABLE_NAME") else null
                }.toSet()
            }

            assertThat(tableNames).contains(
                "laptop",
                "laptop_profile",
                "laptop_usage",
                "laptop_price_history",
                "crawler_run",
                "recommendation_score",
            )

            connection.prepareStatement(
                """
                select column_name
                from information_schema.columns
                where table_schema = 'public'
                  and table_name = 'crawler_run'
                """.trimIndent(),
            ).use { statement ->
                statement.executeQuery().use { resultSet ->
                    val crawlerRunColumns = generateSequence {
                        if (resultSet.next()) resultSet.getString("column_name") else null
                    }.toSet()

                    assertThat(crawlerRunColumns).contains(
                        "filter_profile",
                        "status",
                        "processed_count",
                        "detail_refresh_count",
                        "price_only_updated_count",
                        "failure_samples",
                        "started_at",
                        "ended_at",
                    )
                }
            }

            connection.prepareStatement(
                """
                select conname, convalidated
                from pg_constraint c
                join pg_class t on t.oid = c.conrelid
                join pg_namespace n on n.oid = t.relnamespace
                where n.nspname = 'public'
                  and t.relname = 'laptop'
                  and c.contype = 'c'
                """.trimIndent(),
            ).use { statement ->
                statement.executeQuery().use { resultSet ->
                    val constraints = generateSequence {
                        if (resultSet.next()) resultSet.getString("conname") to resultSet.getBoolean("convalidated") else null
                    }.toMap()

                    assertThat(constraints).containsKeys(
                        "chk_laptop_name_required",
                        "chk_laptop_image_url_required",
                        "chk_laptop_detail_page_required",
                    )
                    assertThat(constraints["chk_laptop_name_required"]).isFalse()
                    assertThat(constraints["chk_laptop_image_url_required"]).isFalse()
                    assertThat(constraints["chk_laptop_detail_page_required"]).isFalse()
                }
            }

            assertThatThrownBy {
                connection.prepareStatement(
                    """
                    insert into public.laptop (name, image_url, detail_page)
                    values ('', 'https://example.com/laptop.jpg', 'https://example.com/detail')
                    """.trimIndent(),
                ).use { statement -> statement.executeUpdate() }
            }.hasMessageContaining("chk_laptop_name_required")

            assertThatThrownBy {
                connection.prepareStatement(
                    """
                    insert into public.laptop (name, image_url, detail_page)
                    values ('Valid Laptop', '   ', 'https://example.com/detail')
                    """.trimIndent(),
                ).use { statement -> statement.executeUpdate() }
            }.hasMessageContaining("chk_laptop_image_url_required")

            assertThatThrownBy {
                connection.prepareStatement(
                    """
                    insert into public.laptop (name, image_url, detail_page)
                    values ('Valid Laptop', 'https://example.com/laptop.jpg', null)
                    """.trimIndent(),
                ).use { statement -> statement.executeUpdate() }
            }.hasMessageContaining("chk_laptop_detail_page_required")

            connection.prepareStatement(
                """
                select conname, convalidated
                from pg_constraint c
                join pg_class t on t.oid = c.conrelid
                join pg_namespace n on n.oid = t.relnamespace
                where n.nspname = 'public'
                  and t.relname = 'laptop_usage'
                  and c.contype = 'c'
                """.trimIndent(),
            ).use { statement ->
                statement.executeQuery().use { resultSet ->
                    val constraints = generateSequence {
                        if (resultSet.next()) resultSet.getString("conname") to resultSet.getBoolean("convalidated") else null
                    }.toMap()

                    assertThat(constraints).containsEntry("chk_laptop_usage_value_required", false)
                }
            }

            val validLaptopId = connection.prepareStatement(
                """
                insert into public.laptop (name, image_url, detail_page)
                values ('Valid Laptop', 'https://example.com/laptop.jpg', 'https://example.com/detail')
                returning id
                """.trimIndent(),
            ).use { statement ->
                statement.executeQuery().use { resultSet ->
                    resultSet.next()
                    resultSet.getLong("id")
                }
            }

            assertThatThrownBy {
                connection.prepareStatement(
                    """
                    insert into public.laptop_usage (laptop_id, laptop_usage)
                    values (?, ' ')
                    """.trimIndent(),
                ).use { statement ->
                    statement.setLong(1, validLaptopId)
                    statement.executeUpdate()
                }
            }.hasMessageContaining("chk_laptop_usage_value_required")

            connection.prepareStatement(
                """
                select column_name
                from information_schema.columns
                where table_schema = 'public'
                  and table_name = 'recommendation_score'
                """.trimIndent(),
            ).use { statement ->
                statement.executeQuery().use { resultSet ->
                    val recommendationScoreColumns = generateSequence {
                        if (resultSet.next()) resultSet.getString("column_name") else null
                    }.toSet()

                    assertThat(recommendationScoreColumns).contains(
                        "laptop_id",
                        "use_case",
                        "gate_score",
                        "static_score",
                        "budget_weight",
                        "updated_at",
                    )
                }
            }

            connection.prepareStatement(
                """
                select column_name
                from information_schema.columns
                where table_schema = 'public'
                  and table_name = 'comment'
                  and is_nullable = 'NO'
                """.trimIndent(),
            ).use { statement ->
                statement.executeQuery().use { resultSet ->
                    val requiredCommentColumns = generateSequence {
                        if (resultSet.next()) resultSet.getString("column_name") else null
                    }.toSet()

                    assertThat(requiredCommentColumns).contains(
                        "id",
                        "author",
                        "content",
                        "pass_word",
                        "laptop_id",
                    )
                }
            }

            connection.prepareStatement(
                """
                select column_name
                from information_schema.columns
                where table_schema = 'public'
                  and table_name = 'comment_invalid_legacy'
                """.trimIndent(),
            ).use { statement ->
                statement.executeQuery().use { resultSet ->
                    val invalidCommentColumns = generateSequence {
                        if (resultSet.next()) resultSet.getString("column_name") else null
                    }.toSet()

                    assertThat(invalidCommentColumns).contains(
                        "original_comment_id",
                        "reason",
                        "archived_at",
                    )
                }
            }
        }
    }
}
