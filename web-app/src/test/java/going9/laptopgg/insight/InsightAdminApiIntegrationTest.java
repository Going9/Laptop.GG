package going9.laptopgg.insight;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:insight-admin;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InsightAdminApiIntegrationTest {
    private static final String TOKEN = UUID.randomUUID().toString();
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Seoul"));

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("LAPTOPGG_ADMIN_API_TOKEN", () -> TOKEN);
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void resetInsightRows() {
        InsightTestDatabase.ensureMigrated(dataSource);
        jdbc.sql("delete from insight_daily").update();
    }

    @Test
    void adminDemandRequiresBearerTokenAndValidatesDays() throws Exception {
        String url = "/api/admin/laptops/insight/demand";
        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        mvc.perform(get(url).with(httpBasic("laptopgg", UUID.randomUUID().toString())))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(url).header("Authorization", "Bearer " + UUID.randomUUID()))
                .andExpect(status().isUnauthorized());

        mvc.perform(get(url).header("Authorization", "Bearer " + TOKEN).param("days", "14"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days").value(14))
                .andExpect(jsonPath("$.gaps").isArray());
        mvc.perform(get(url).header("Authorization", "Bearer " + TOKEN).param("days", "0"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(url).header("Authorization", "Bearer " + TOKEN).param("days", "181"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(url).header("Authorization", "Bearer " + TOKEN).param("days", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days").value(1));
    }

    @Test
    void returnsSortedGapsAndCollectsPublicEventsWithoutAuthentication() throws Exception {
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.RESULT_EMPTY, "check", 0,
                "DOCUMENT", 5, "DAILY", "WINDOWS_PREINSTALLED", 5);
        InsightTestDatabase.insertRow(jdbc, TODAY, InsightEvent.RESULT_EMPTY, "check", 0,
                "CODING", 8, "SOMETIMES", "MACOS", 9);

        mvc.perform(get("/api/admin/laptops/insight/demand")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gaps[0].purpose").value("CODING"))
                .andExpect(jsonPath("$.gaps[0].budgetUpperWon").value(800000))
                .andExpect(jsonPath("$.gaps[0].carry").value("SOMETIMES"))
                .andExpect(jsonPath("$.gaps[0].os").value("MACOS"))
                .andExpect(jsonPath("$.gaps[0].count").value(9))
                .andExpect(jsonPath("$.gaps[0].priority").value(9))
                .andExpect(jsonPath("$.gaps[1].purpose").value("DOCUMENT"))
                .andExpect(jsonPath("$.gaps[1].count").value(5))
                .andExpect(jsonPath("$.emptyConditions[0].count").value(9));

        jdbc.sql("""
                insert into laptop (name, image_url, detail_page, price_checked_at, affiliate_active, offer_status)
                values ('Insight fixture', '/fixture.svg', '/fixture', current_timestamp, false, 'AVAILABLE')
                """).update();
        long laptopId = jdbc.sql("select id from laptop where name = 'Insight fixture'")
                .query((rs, rowNum) -> rs.getLong(1))
                .single();
        String payload = """
                {"event":"BUY_CLICK","slot":"A","laptopId":%d,"purpose":"DOCUMENT",
                 "budget":1200000,"carry":"DAILY"}
                """.formatted(laptopId);
        mvc.perform(post("/api/events").contentType(MediaType.TEXT_PLAIN).content(payload))
                .andExpect(status().isNoContent());
        assertThat(InsightTestDatabase.totalCount(jdbc, InsightEvent.BUY_CLICK)).isEqualTo(1);

        mvc.perform(post("/api/events").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"event\":\"BUY_CLICK\",\"slot\":\"A\",\"laptopId\":999999}"))
                .andExpect(status().isNoContent());
        assertThat(InsightTestDatabase.totalCount(jdbc, InsightEvent.BUY_CLICK)).isEqualTo(1);

        mvc.perform(post("/api/events").contentType(MediaType.TEXT_PLAIN).content(payload)
                        .header("Sec-Fetch-Site", "cross-site"))
                .andExpect(status().isForbidden());
        assertThat(InsightTestDatabase.totalCount(jdbc, InsightEvent.BUY_CLICK)).isEqualTo(1);
    }
}
