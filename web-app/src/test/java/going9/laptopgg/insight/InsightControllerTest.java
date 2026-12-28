package going9.laptopgg.insight;

import javax.sql.DataSource;
import going9.laptopgg.web.InsightController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InsightControllerTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-25T16:30:00Z"), ZoneOffset.UTC);

    private JdbcClient jdbc;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        DataSource dataSource = InsightTestDatabase.h2();
        InsightTestDatabase.migrate(dataSource);
        InsightTestDatabase.createMinimalLaptopTable(dataSource);
        jdbc = JdbcClient.create(dataSource);
        jdbc.sql("insert into laptop (id, name) values (42, 'Fixture')").update();
        InsightRecorder recorder = new InsightRecorder(jdbc, CLOCK);
        EventRateLimiter limiter = new EventRateLimiter(CLOCK);
        mvc = MockMvcBuilders.standaloneSetup(new InsightController(recorder, limiter)).build();
    }

    @Test
    void questionPurchaseSlotIsAcceptedAndStored() throws Exception {
        mvc.perform(request("{\"event\":\"BUY_CLICK\",\"slot\":\"question\",\"laptopId\":42}", MediaType.APPLICATION_JSON))
                .andExpect(status().isNoContent());
        assertThat(jdbc.sql("select slot from insight_daily where event = 'BUY_CLICK'").query(String.class).single())
                .isEqualTo("question");
    }

    @Test
    void acceptsJsonAndTextPlainBodiesAndAggregatesIntoDailyBuckets() throws Exception {
        String json = """
                {"event":"BUY_CLICK","slot":"A","laptopId":42,"purpose":"DOCUMENT",
                 "budget":1200000,"carry":"DAILY"}
                """;
        mvc.perform(request(json, MediaType.APPLICATION_JSON))
                .andExpect(status().isNoContent());
        String text = """
                {"event":"ADJUST_CLICK","slot":"B","laptopId":42,"purpose":"CODING",
                 "budget":700000,"carry":"HOME"}
                """;
        mvc.perform(request(text, MediaType.TEXT_PLAIN))
                .andExpect(status().isNoContent());

        List<Row> rows = jdbc.sql("""
                select event_date, event, slot, laptop_id, purpose, budget_band, carry, count
                from insight_daily
                order by event
                """)
                .query((rs, rowNum) -> new Row(
                        rs.getObject("event_date", LocalDate.class),
                        rs.getString("event"),
                        rs.getString("slot"),
                        rs.getLong("laptop_id"),
                        rs.getString("purpose"),
                        rs.getInt("budget_band"),
                        rs.getString("carry"),
                        rs.getLong("count")))
                .list();
        assertThat(rows).containsExactly(
                new Row(LocalDate.of(2026, 12, 26), "ADJUST_CLICK", "B", 42, "CODING", 7, "HOME", 1),
                new Row(LocalDate.of(2026, 12, 26), "BUY_CLICK", "A", 42, "DOCUMENT", 12, "DAILY", 1));
    }

    @Test
    void rejectsValuesOutsideAllowListMalformedJsonAndOversizedBodies() throws Exception {
        List<MockHttpServletRequestBuilder> rejected = List.of(
                request("{\"event\":\"PAGE_VIEW\",\"slot\":\"A\",\"laptopId\":42}", MediaType.APPLICATION_JSON),
                request("{\"event\":\"RESULT_SHOWN\",\"slot\":\"A\",\"laptopId\":42}", MediaType.APPLICATION_JSON),
                request("{\"event\":\"BUY_CLICK\",\"slot\":\"home\",\"laptopId\":42}", MediaType.APPLICATION_JSON),
                request("{\"event\":\"BUY_CLICK\",\"laptopId\":42}", MediaType.APPLICATION_JSON),
                request("{\"event\":\"BUY_CLICK\",\"slot\":\"A\",\"laptopId\":42,\"purpose\":\"UNKNOWN\"}",
                        MediaType.APPLICATION_JSON),
                request("{\"event\":\"BUY_CLICK\",\"slot\":\"A\",\"laptopId\":42,\"budget\":-1}",
                        MediaType.APPLICATION_JSON),
                request("{\"event\":\"BUY_CLICK\",\"slot\":\"A\",\"laptopId\":42,\"carry\":\"NEVER\"}",
                        MediaType.APPLICATION_JSON),
                request("{\"event\":\"BUY_CLICK\",\"slot\":\"A\",\"laptopId\":42,\"os\":[\"LINUX\"]}",
                        MediaType.APPLICATION_JSON),
                request("{", MediaType.APPLICATION_JSON),
                request("[]", MediaType.APPLICATION_JSON),
                request("{\"event\":\"BUY_CLICK\",\"slot\":\"A\",\"laptopId\":42,\"padding\":\""
                        + "x".repeat(2100) + "\"}", MediaType.TEXT_PLAIN));
        for (MockHttpServletRequestBuilder builder : rejected) {
            mvc.perform(builder).andExpect(status().isBadRequest());
        }
        assertThat(InsightTestDatabase.totalCount(jdbc, InsightEvent.BUY_CLICK)).isZero();
        assertThat(InsightTestDatabase.totalCount(jdbc, InsightEvent.ADJUST_CLICK)).isZero();
    }

    @Test
    void rejectsCrossSiteRequestsButAllowsSameOrigin() throws Exception {
        String payload = "{\"event\":\"ADJUST_CLICK\",\"slot\":\"A\"}";
        mvc.perform(request(payload, MediaType.TEXT_PLAIN).header("Sec-Fetch-Site", "cross-site"))
                .andExpect(status().isForbidden());
        assertThat(InsightTestDatabase.totalCount(jdbc, InsightEvent.ADJUST_CLICK)).isZero();

        mvc.perform(request(payload, MediaType.TEXT_PLAIN).header("Sec-Fetch-Site", "same-origin"))
                .andExpect(status().isNoContent());
        assertThat(InsightTestDatabase.totalCount(jdbc, InsightEvent.ADJUST_CLICK)).isEqualTo(1);
    }

    @Test
    void limitsEachClientAddressToThirtyRequestsPerMinute() throws Exception {
        String payload = "{\"event\":\"ADJUST_CLICK\",\"slot\":\"A\"}";
        for (int attempt = 0; attempt < 30; attempt++) {
            mvc.perform(request(payload, MediaType.TEXT_PLAIN).with(req -> {
                        req.setRemoteAddr("203.0.113.20");
                        return req;
                    }))
                    .andExpect(status().isNoContent());
        }
        mvc.perform(request(payload, MediaType.TEXT_PLAIN).with(req -> {
                    req.setRemoteAddr("203.0.113.20");
                    return req;
                }))
                .andExpect(status().isTooManyRequests());
        mvc.perform(request(payload, MediaType.TEXT_PLAIN).with(req -> {
                    req.setRemoteAddr("203.0.113.21");
                    return req;
                }))
                .andExpect(status().isNoContent());
        assertThat(InsightTestDatabase.totalCount(jdbc, InsightEvent.ADJUST_CLICK)).isEqualTo(31);
    }

    @Test
    void doesNotRecordRequestsForMissingOrNonexistentLaptopIds() throws Exception {
        mvc.perform(request("{\"event\":\"BUY_CLICK\",\"slot\":\"A\",\"laptopId\":999999}",
                        MediaType.APPLICATION_JSON))
                .andExpect(status().isNoContent());
        assertThat(InsightTestDatabase.totalCount(jdbc, InsightEvent.BUY_CLICK)).isZero();

        mvc.perform(request("{\"event\":\"BUY_CLICK\",\"slot\":\"A\",\"laptopId\":0}",
                        MediaType.APPLICATION_JSON))
                .andExpect(status().isNoContent());
        assertThat(InsightTestDatabase.totalCount(jdbc, InsightEvent.BUY_CLICK)).isZero();

        mvc.perform(request("{\"event\":\"BUY_CLICK\",\"slot\":\"A\",\"laptopId\":42}",
                        MediaType.APPLICATION_JSON))
                .andExpect(status().isNoContent());
        assertThat(InsightTestDatabase.totalCount(jdbc, InsightEvent.BUY_CLICK)).isEqualTo(1);

        mvc.perform(request("{\"event\":\"ADJUST_CLICK\",\"slot\":\"A\"}", MediaType.TEXT_PLAIN))
                .andExpect(status().isNoContent());
        assertThat(InsightTestDatabase.totalCount(jdbc, InsightEvent.ADJUST_CLICK)).isEqualTo(1);
        long zeroLaptopCount = jdbc.sql("""
                select count from insight_daily
                where event = 'ADJUST_CLICK' and slot = 'A' and laptop_id = 0
                """)
                .query((rs, rowNum) -> rs.getLong(1))
                .single();
        assertThat(zeroLaptopCount).isEqualTo(1);
    }

    private MockHttpServletRequestBuilder request(String body, MediaType mediaType) {
        return post("/api/events").contentType(mediaType).content(body);
    }

    private record Row(
            LocalDate eventDate,
            String event,
            String slot,
            long laptopId,
            String purpose,
            int budgetBand,
            String carry,
            long count
    ) {
    }
}
