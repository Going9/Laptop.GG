package going9.laptopgg.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminLaptopApiIntegrationTest {
    private static final String token = UUID.randomUUID().toString();

    @DynamicPropertySource
    static void credentials(DynamicPropertyRegistry props) {
        props.add("LAPTOPGG_ADMIN_API_TOKEN", () -> token);
        props.add("LAPTOPGG_AFFILIATE_ONLY", () -> true);
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JsonMapper mapper;

    @Autowired
    private DataSource dataSource;

    private record OfferChange(int price, String linkEnd) {
    }

    @Test
    void interpretPreviewRequiresAdminTokenAndReturnsComparisonShape() throws Exception {
        String url = "/api/admin/laptops/interpret-preview";
        String body = "{\"text\":\"예산 100만원 문서 작업\"}";
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());

        String response = mvc.perform(post(url).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = mapper.readTree(response);
        assertThat(json.at("/current/budgetWon").asInt()).isEqualTo(1_000_000);
        assertThat(json.at("/currentMs").isIntegralNumber()).isTrue();
        assertThat(json.at("/template/fields").isObject()).isTrue();
        assertThat(json.at("/template/category").isNull()).isTrue();
        assertThat(json.at("/templateMs").isIntegralNumber()).isTrue();
        assertThat(json.get("dropped").isArray()).isTrue();
        assertThat(json.get("downgraded").isArray()).isTrue();

        String customResponse = mvc.perform(post(url).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"예산 100만원 문서 작업\",\"instructions\":\"시험 지시문\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(mapper.readTree(customResponse).at("/current/budgetWon").asInt()).isEqualTo(1_000_000);

        String noCurrentResponse = mvc.perform(post(url).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"예산 100만원 문서 작업\",\"includeCurrent\":false}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode noCurrent = mapper.readTree(noCurrentResponse);
        assertThat(noCurrent.at("/current").isNull()).isTrue();
        assertThat(noCurrent.at("/currentMs").asLong()).isZero();
        assertThat(noCurrent.at("/template/fields").isObject()).isTrue();

        String tooLong = "{\"text\":\"" + "가".repeat(501) + "\"}";
        mvc.perform(post(url).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(tooLong))
                .andExpect(status().isBadRequest());
        String instructionsTooLong = "{\"text\":\"예산 100만원\",\"instructions\":\""
                + "가".repeat(8_001) + "\"}";
        mvc.perform(post(url).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(instructionsTooLong))
                .andExpect(status().isBadRequest());
        mvc.perform(post(url).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createUpdateAndDisableFromRealApiUpdatesPublicDetailAndHistory() throws Exception {
        String url = "/api/admin/laptops";
        String body = """
                {"name":"LG Catalog integration laptop","price":980000,"weight":1.25,"screenSize":14,
                 "ramSize":16,"storageCapacity":512,"cpu":"Core Ultra 7 155H",
                 "affiliateUrl":"https://link.coupang.com/a/fixture","unexpected":"ignored"}
                """;
        String auth = "Bearer " + token;
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(url).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content(body.replace("link.coupang.com", "unrelated.example")))
                .andExpect(status().isBadRequest());
        mvc.perform(post(url).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("bad_request"));
        Long id = mapper.readTree(mvc.perform(post(url).header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.manufacturer").value("LG"))
                .andReturn().getResponse().getContentAsByteArray()).get("id").asLong();
        mvc.perform(get(url).header("Authorization", auth).param("q", "Catalog integration laptop"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id.intValue()))
                .andExpect(jsonPath("$[0].manufacturer").value("LG"));
        mvc.perform(post(url).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
        mvc.perform(put(url + "/" + id).header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.replace("980000", "970000")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(970000));
        mvc.perform(patch(url + "/" + id + "/offer").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":960000,\"affiliateUrl\":\"https://link.coupang.com/a/revised\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(960000))
                .andExpect(jsonPath("$.ramSize").value(16))
                .andExpect(jsonPath("$.screenSize").value(14));

        List<OfferChange> changes = List.of(
                new OfferChange(980000, "fixture"),
                new OfferChange(970000, "fixture"),
                new OfferChange(960000, "revised"));
        assertThat(offerHistory(id)).isEqualTo(changes);
        mvc.perform(offer(id, 960000, "revised")).andExpect(status().isOk());
        mvc.perform(offer(id, 0, "revised")).andExpect(status().isBadRequest());
        assertThat(offerHistory(id)).isEqualTo(changes);
        mvc.perform(offer(id, 960000, "relinked")).andExpect(status().isOk());
        mvc.perform(offer(id, 960000, "revised")).andExpect(status().isOk());
        assertThat(offerHistory(id)).isEqualTo(List.of(
                new OfferChange(980000, "fixture"),
                new OfferChange(970000, "fixture"),
                new OfferChange(960000, "revised"),
                new OfferChange(960000, "relinked"),
                new OfferChange(960000, "revised")));

        mvc.perform(get("/api/laptops").param("id", id.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.manufacturer").value("LG"))
                .andExpect(jsonPath("$.asGrade").doesNotExist())
                .andExpect(jsonPath("$.tier").doesNotExist())
                .andExpect(jsonPath("$.detailPage").doesNotExist())
                .andExpect(jsonPath("$.usage").doesNotExist());
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(
                     "update laptop set affiliate_active = false, affiliate_url = null where id = ?")) {
            statement.setLong(1, id);
            assertThat(statement.executeUpdate()).isEqualTo(1);
        }
        mvc.perform(get("/api/laptops").param("id", id.toString()))
                .andExpect(status().isNotFound());
        mvc.perform(patch(url + "/" + id + "/offer").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":960000,\"affiliateUrl\":\"https://link.coupang.com/a/revised\"}"))
                .andExpect(status().isOk());

        String colorUrl = url + "/" + id + "/display-color";
        String colorInput = """
                {"colorGamut":"sRGB 100%, DCI-P3 ≥95%","gamutSourceUrl":"https://example.com/spec",
                 "deltaE":2,"deltaEQualifier":"LT","deltaEMethod":"평균 ΔE2000",
                 "accuracySourceUrl":"https://example.com/report","evidenceNote":"패널 대조 메모"}
                """;
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(
                     "update laptop set is_ram_replaceable = false, is_supports_pd_charging = true, "
                             + "usbccount = 2, usbacount = 1 where id = ?")) {
            statement.setLong(1, id);
            assertThat(statement.executeUpdate()).isEqualTo(1);
        }
        List<String> before = readPriceState(id);
        String source = "https://www.coupang.com/vp/products/123?itemId=456&vendorItemId=789";
        mvc.perform(setSource(id, "https://link.coupang.com/a/fixture"))
                .andExpect(status().isBadRequest());
        mvc.perform(setSource(id, source + "&from=share"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sourceProductUrl").value(source));
        assertThat(readPriceState(id)).isEqualTo(before);
        mvc.perform(get(url + "/" + id).header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sourceProductUrl").value(source));
        mvc.perform(get("/api/laptops").param("id", id.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sourceProductUrl").doesNotExist());

        mvc.perform(put(colorUrl).contentType(MediaType.APPLICATION_JSON).content(colorInput))
                .andExpect(status().isUnauthorized());
        mvc.perform(put(colorUrl).header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"deltaE\":2}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put(colorUrl).header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"colorGamut\":\"sRGB 100%\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put(colorUrl).header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content(colorInput))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayColor.deltaE").value(2));
        assertThat(readPriceState(id)).isEqualTo(before);
        String publicJson = mvc.perform(get("/api/laptops").param("id", id.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayColor.colorGamut").value("sRGB 100%, DCI-P3 ≥95%"))
                .andExpect(jsonPath("$.displayColor.evidenceNote").doesNotExist())
                .andExpect(jsonPath("$.displayColor.deltaE").doesNotExist())
                .andExpect(jsonPath("$.displayColor.deltaEMethod").doesNotExist())
                .andExpect(jsonPath("$.displayColor.gamutSourceUrl").doesNotExist())
                .andExpect(jsonPath("$.displayColor.accuracySourceUrl").doesNotExist())
                .andExpect(jsonPath("$.isRamReplaceable").value(false))
                .andExpect(jsonPath("$.isSupportsPdCharging").value(true))
                .andExpect(jsonPath("$.usbCCount").value(2))
                .andExpect(jsonPath("$.usbACount").value(1))
                .andReturn().getResponse().getContentAsString();
        assertThat(publicJson).contains("\"evidenceNote\":null", "\"deltaE\":null");

        mvc.perform(delete(url + "/" + id).header("Authorization", auth))
                .andExpect(status().isNoContent());
        List<String> inactive = readPriceState(id);
        mvc.perform(put(colorUrl).header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"colorGamut\":\"Display P3\",\"gamutSourceUrl\":\"https://example.com/p3\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayColor.deltaE").doesNotExist());
        assertThat(readPriceState(id)).isEqualTo(inactive);
        mvc.perform(get(url + "/" + id).header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(get("/api/laptops").param("id", id.toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void manufacturerResolvesFromNameOrSupplierRejectsConflictAndReDerivesOnRename() throws Exception {
        String url = "/api/admin/laptops";
        String auth = "Bearer " + token;
        String affiliate = "https://link.coupang.com/a/manufacturer-test";
        mvc.perform(post(url).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"MysteryBook 15","price":900000,"affiliateUrl":"%s"}
                                """.formatted(affiliate)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("제조사를 확인할 수 없어요."));
        mvc.perform(post(url).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"삼성전자 갤럭시북","manufacturer":"LG","price":900000,
                                 "affiliateUrl":"%s"}
                                """.formatted(affiliate)))
                .andExpect(status().isBadRequest());
        String created = mvc.perform(post(url).header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"삼성전자 갤럭시북","manufacturer":"Samsung","price":900000,
                                 "affiliateUrl":"%s"}
                                """.formatted(affiliate)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.manufacturer").value("SAMSUNG"))
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(created).get("id").asLong();
        mvc.perform(get("/api/admin/laptops/" + id).header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.manufacturer").value("SAMSUNG"));
        mvc.perform(put(url + "/" + id).header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"LG 그램 16","manufacturer":"SAMSUNG","price":900000,
                                 "affiliateUrl":"%s"}
                                """.formatted(affiliate)))
                .andExpect(status().isBadRequest());
        mvc.perform(put(url + "/" + id).header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"LG 그램 16","price":900000,"affiliateUrl":"%s"}
                                """.formatted(affiliate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.manufacturer").value("LG"));
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement("select manufacturer from laptop where id = ?")) {
            statement.setLong(1, id);
            try (var rows = statement.executeQuery()) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString(1)).isEqualTo("LG");
            }
        }
        mvc.perform(get("/api/laptops").param("id", Long.toString(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.manufacturer").value("LG"));
        mvc.perform(post(url).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"그램 Pro","manufacturer":"LG","price":900000,
                                 "affiliateUrl":"https://link.coupang.com/a/manufacturer-only"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.manufacturer").value("LG"));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder offer(
            long id, int price, String link) {
        return patch("/api/admin/laptops/" + id + "/offer")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"price\":" + price + ",\"affiliateUrl\":\"https://link.coupang.com/a/"
                        + link + "\"}");
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder setSource(long id, String value) {
        return put("/api/admin/laptops/" + id + "/source")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sourceProductUrl\":\"" + value + "\"}");
    }

    private List<OfferChange> offerHistory(long id) throws Exception {
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(
                     "select price, affiliate_url from laptop_offer_price_history where laptop_id=? order by id")) {
            statement.setLong(1, id);
            try (var rows = statement.executeQuery()) {
                List<OfferChange> result = new ArrayList<>();
                while (rows.next()) {
                    String link = rows.getString(2);
                    result.add(new OfferChange(rows.getInt(1), link.substring(link.lastIndexOf('/') + 1)));
                }
                return result;
            }
        }
    }

    private List<String> readPriceState(long id) throws Exception {
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(
                     "select price,price_checked_at,affiliate_url,affiliate_active from laptop where id=?")) {
            statement.setLong(1, id);
            try (var rows = statement.executeQuery()) {
                assertThat(rows.next()).isTrue();
                return Arrays.asList(rows.getString(1), rows.getString(2), rows.getString(3), rows.getString(4));
            }
        }
    }
}
