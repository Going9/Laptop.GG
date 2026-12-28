package going9.laptopgg.web;

import going9.laptopgg.recommendation.Manufacturer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "LAPTOPGG_AFFILIATE_ONLY=true",
        "spring.datasource.url=jdbc:h2:mem:admin-spec-quality;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminLaptopSpecAndQualityIntegrationTest {
    private static final String token = UUID.randomUUID().toString();
    private static final String auth = "Bearer " + token;

    @DynamicPropertySource
    static void token(DynamicPropertyRegistry properties) {
        properties.add("LAPTOPGG_ADMIN_API_TOKEN", () -> token);
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JsonMapper mapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void specsUpdateOnlySentFieldsClearsExplicitNullsAndStoresEvidence() throws Exception {
        long id = create("사양 테스트", 900_000,
                "https://www.coupang.com/vp/products/123?itemId=4&vendorItemId=5", false,
                "Core Ultra 5 125H", "Intel Graphics", 16, 512, 1.2, 14, "Windows 11 Home");
        String specs = """
                {"cpuManufacturer":"인텔","resolution":"1920x1200","brightness":300,"refreshRate":120,
                 "ramType":"LPDDR5X","ramReplaceable":false,"tgp":0,"thunderboltCount":1,
                 "usbCCount":2,"usbACount":1,"sdCard":"microSD","supportsPdCharging":true,
                 "batteryCapacity":60.0,"storageSlotCount":1,"modelFamily":"FAMILY-14",
                 "evidence":[{"field":"resolution","value":"1920x1200","sourceType":"MANUFACTURER",
                   "sourceUrl":"https://example.com/spec","verifiedAt":"2026-12-20T03:00:00Z"}]}
                """;
        mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content(specs))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolution").value("1920x1200"))
                .andExpect(jsonPath("$.modelFamily").value("FAMILY-14"))
                .andExpect(jsonPath("$.evidence[0].field").value("resolution"))
                .andExpect(jsonPath("$.evidence[0].sourceUrl").value("https://example.com/spec"));
        mvc.perform(get("/api/admin/laptops/" + id + "/specs").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.brightness").value(300))
                .andExpect(jsonPath("$.evidence.length()").value(1));

        String evidenceResponse = mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sdCard":null,"brightness":null,"evidence":[{"field":"modelFamily",
                                 "value":"FAMILY-14","sourceType":"REVIEW",
                                 "sourceUrl":"https://example.com/review","verifiedAt":"2026-12-21T00:00:00Z"}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolution").value("1920x1200"))
                .andExpect(jsonPath("$.sdCard").doesNotExist())
                .andExpect(jsonPath("$.brightness").doesNotExist())
                .andExpect(jsonPath("$.evidence.length()").value(2))
                .andExpect(jsonPath("$.evidence[0].field").value("modelFamily"))
                .andReturn().getResponse().getContentAsString();
        assertThat(evidenceResponse).contains("\"field\":\"resolution\"");

        mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brightness\":100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("밝기")));
        mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"batteryCapacity\":150}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"storageSlotCount\":21}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString(
                        "저장 슬롯 수(기본 SSD 자리 포함)")))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("추가 저장 슬롯"))));
        mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"evidence":[{"field":"resolution","value":"1920x1200",
                                 "sourceType":"BLOG","sourceUrl":"https://example.com/spec",
                                 "verifiedAt":"2026-12-20T03:00:00Z"}]}
                                """))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resolution\":\"bad\"}"))
                .andExpect(status().isOk());

        long invalidId = create("무게 이상", 900_000,
                "https://www.coupang.com/vp/products/124?itemId=4&vendorItemId=5", false,
                "Core Ultra 5 125H", "Intel Graphics", 16, 512, 0.1, 14, "Windows 11 Home");
        mvc.perform(put("/api/admin/laptops/" + invalidId + "/specs")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resolution\":\"1920x1200\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("무게")));
        mvc.perform(get("/api/admin/laptops/" + invalidId + "/specs").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolution").doesNotExist());
    }

    @Test
    void clearingWeightClearsSpecIssueAndReportsMissingWeightWithoutTouchingOffer() throws Exception {
        long id = create("무게 보류 해제", 900_000,
                "https://www.coupang.com/vp/products/301?itemId=4&vendorItemId=5", false,
                "Core Ultra 5 125H", "Intel Graphics", 16, 512, 0.512, 14, "Windows 11 Home");
        insertEvidence(id, "weight", "0.512", "https://example.com/weight");
        insertEvidence(id, "resolution", "1920x1200", "https://example.com/resolution");
        OfferSnapshot offerBefore = offerSnapshot(id);
        int historyBefore = priceHistoryCount(id);
        EvidenceSnapshot resolutionBefore = evidenceRow(id, "resolution");
        assertThat(issuesFor(qualityReport(), id)).extracting(issue -> issue.get("code").asText())
                .contains("SPEC_ISSUE");
        int dailyRequiredUnknownBefore = excludedCount(dailyRecommendations(), "REQUIRED_UNKNOWN");

        mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"weight\":null,\"recommendationReason\":\"새 문구\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weight").doesNotExist())
                .andExpect(jsonPath("$.recommendationReason").value("새 문구"))
                .andExpect(jsonPath("$.evidence.length()").value(1))
                .andExpect(jsonPath("$.evidence[0].field").value("resolution"));
        mvc.perform(get("/api/admin/laptops/" + id + "/specs").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weight").doesNotExist())
                .andExpect(jsonPath("$.recommendationReason").value("새 문구"))
                .andExpect(jsonPath("$.evidence.length()").value(1));

        List<JsonNode> issues = issuesFor(qualityReport(), id);
        assertThat(issues).extracting(issue -> issue.get("code").asText())
                .doesNotContain("SPEC_ISSUE");
        JsonNode missing = issueWithCode(issues, "MISSING_REQUIRED_SPEC");
        assertThat(missing).isNotNull();
        assertThat(missing.get("description").asText()).contains("무게");

        mvc.perform(get("/laptops/" + id))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .content().string(org.hamcrest.Matchers.containsString("쿠팡에서 보기")));
        mvc.perform(get("/api/laptops").param("id", Long.toString(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.affiliateUrl")
                        .value(org.hamcrest.Matchers.startsWith("https://link.coupang.com/a/")))
                .andExpect(jsonPath("$.purchaseBlockedReason").doesNotExist())
                .andExpect(jsonPath("$.weight").doesNotExist());
        JsonNode daily = dailyRecommendations();
        assertThat(containsRecommendationId(daily, id)).isFalse();
        assertThat(excludedCount(daily, "REQUIRED_UNKNOWN"))
                .isGreaterThan(dailyRequiredUnknownBefore);

        assertThat(offerSnapshot(id)).isEqualTo(offerBefore);
        assertThat(priceHistoryCount(id)).isEqualTo(historyBefore);
        assertThat(evidenceRow(id, "resolution")).isEqualTo(resolutionBefore);
        assertThat(evidenceCount(id)).isEqualTo(1);
        mvc.perform(delete("/api/admin/laptops/" + id).header("Authorization", auth))
                .andExpect(status().isNoContent());
    }

    @Test
    void qualityRecognizesA18ProAndValidIntelGraphicsCombination() throws Exception {
        long apple = create("A18 Pro 품질", 900_000,
                "https://www.coupang.com/vp/products/304?itemId=4&vendorItemId=5", false,
                "Apple A18 Pro", "5코어 GPU", 8, 256, 1.23, 13, "macOS Tahoe");
        long intel = create("Intel 그래픽 조합 품질", 900_000,
                "https://www.coupang.com/vp/products/305?itemId=4&vendorItemId=5", false,
                "Core Ultra 7 356H", "Intel Graphics", 16, 512, 1.2, 14, "Windows 11 Home");
        JsonNode report = qualityReport();
        assertThat(issuesFor(report, apple)).extracting(issue -> issue.get("code").asText())
                .doesNotContain("UNKNOWN_CHIP");
        assertThat(issuesFor(report, intel)).extracting(issue -> issue.get("code").asText())
                .doesNotContain("SPEC_ISSUE", "UNKNOWN_CHIP");
        mvc.perform(delete("/api/admin/laptops/" + apple).header("Authorization", auth))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/laptops/" + intel).header("Authorization", auth))
                .andExpect(status().isNoContent());
    }

    @Test
    void graphicsUpdateFixesCpuGpuCombinationWithoutReactivatingOrTouchingOffer() throws Exception {
        long id = create("그래픽 조합 수정", 900_000,
                "https://www.coupang.com/vp/products/302?itemId=4&vendorItemId=5", false,
                "Core Ultra 7 356H", "Intel Arc B390", 16, 512, 1.2, 14, "Windows 11 Home");
        mvc.perform(delete("/api/admin/laptops/" + id).header("Authorization", auth))
                .andExpect(status().isNoContent());
        insertEvidence(id, "resolution", "1920x1200", "https://example.com/resolution");
        OfferSnapshot offerBefore = offerSnapshot(id);
        assertThat(offerBefore.affiliateActive()).isFalse();
        int historyBefore = priceHistoryCount(id);
        EvidenceSnapshot resolutionBefore = evidenceRow(id, "resolution");

        String updated = mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"graphicsType":"Intel Graphics",
                                 "evidence":[{"field":"graphicsType","value":"Intel Graphics",
                                  "sourceType":"MANUFACTURER","sourceUrl":"https://example.com/gpu",
                                  "verifiedAt":"2026-12-20T03:00:00Z"}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.graphicsType").value("Intel Graphics"))
                .andExpect(jsonPath("$.evidence.length()").value(2))
                .andReturn().getResponse().getContentAsString();
        assertThat(updated).contains("\"field\":\"graphicsType\"", "\"field\":\"resolution\"",
                "https://example.com/gpu");

        assertThat(offerSnapshot(id)).isEqualTo(offerBefore);
        assertThat(offerSnapshot(id).affiliateActive()).isFalse();
        assertThat(priceHistoryCount(id)).isEqualTo(historyBefore);
        assertThat(evidenceRow(id, "resolution")).isEqualTo(resolutionBefore);
        assertThat(evidenceRow(id, "graphicsType").value()).isEqualTo("Intel Graphics");
        assertThat(evidenceCount(id)).isEqualTo(2);
    }

    @Test
    void invalidNewSpecValuesAndConflictingCombinationAreRejectedAtomically() throws Exception {
        long id = create("새 사양 검증", 900_000,
                "https://www.coupang.com/vp/products/303?itemId=4&vendorItemId=5", false,
                "Core Ultra 5 125H", "Intel Graphics", 16, 512, 1.2, 14, "Windows 11 Home");
        mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"cpu":"Core Ultra 5 125H","graphicsType":"Intel Graphics",
                                 "weight":1.25,"recommendationReason":"기존 문구","resolution":"1920x1200",
                                 "evidence":[{"field":"resolution","value":"1920x1200",
                                  "sourceType":"MANUFACTURER","sourceUrl":"https://example.com/spec",
                                  "verifiedAt":"2026-12-20T03:00:00Z"}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weight").value(1.25))
                .andExpect(jsonPath("$.recommendationReason").value("기존 문구"));
        String specsBefore = mvc.perform(get("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        OfferSnapshot offerBefore = offerSnapshot(id);
        int historyBefore = priceHistoryCount(id);
        EvidenceSnapshot resolutionBefore = evidenceRow(id, "resolution");
        List<String> invalidBodies = List.of(
                "{\"weight\":0}",
                "{\"weight\":21}",
                "{\"weight\":\"1.2\"}",
                "{\"cpu\":\"" + "가".repeat(256) + "\"}",
                "{\"graphicsType\":\"" + "가".repeat(256) + "\"}",
                "{\"recommendationReason\":\"" + "가".repeat(1001) + "\"}",
                "{\"recommendationReason\":\"바뀌면 안 됨\",\"weight\":0}",
                mapper.writeValueAsString(Map.of("recommendationReason", "bad\u0007reason")),
                mapper.writeValueAsString(Map.of("cpu", "bad\u0007cpu")),
                "{\"cpu\":\"Core Ultra 7 356H\",\"graphicsType\":\"Intel Arc B390\"}");
        for (String body : invalidBodies) {
            mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                            .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
            assertThat(offerSnapshot(id)).as(body).isEqualTo(offerBefore);
            assertThat(priceHistoryCount(id)).as(body).isEqualTo(historyBefore);
            assertThat(evidenceRow(id, "resolution")).as(body).isEqualTo(resolutionBefore);
            assertThat(evidenceCount(id)).as(body).isEqualTo(1);
        }
        String specsAfter = mvc.perform(get("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(mapper.readTree(specsAfter)).isEqualTo(mapper.readTree(specsBefore));
        mvc.perform(delete("/api/admin/laptops/" + id).header("Authorization", auth))
                .andExpect(status().isNoContent());
    }

    @Test
    void specsEvidenceMergesOnlySentFieldsClearsRemovedFieldAndRejectsIntegerOverflow() throws Exception {
        long id = create("근거 병합 테스트", 900_000,
                "https://www.coupang.com/vp/products/223?itemId=4&vendorItemId=5", false,
                "Core Ultra 5 125H", "Intel Graphics", 16, 512, 1.2, 14, "Windows 11 Home");
        mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"resolution":"1920x1200","brightness":300,
                                 "evidence":[
                                  {"field":"resolution","value":"1920x1200","sourceType":"MANUFACTURER",
                                   "sourceUrl":"https://example.com/r1","verifiedAt":"2026-12-20T03:00:00Z"},
                                  {"field":"brightness","value":"300","sourceType":"REVIEW",
                                   "sourceUrl":"https://example.com/b1","verifiedAt":"2026-12-20T03:00:00Z"}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evidence.length()").value(2));

        String updated = mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"evidence":[{"field":"brightness","value":"320","sourceType":"REVIEW",
                                 "sourceUrl":"https://example.com/b2","verifiedAt":"2026-12-21T03:00:00Z"}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evidence.length()").value(2))
                .andReturn().getResponse().getContentAsString();
        assertThat(updated).contains("https://example.com/r1", "https://example.com/b2");

        String cleared = mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"resolution":null,
                                 "evidence":[{"field":"brightness","value":"320","sourceType":"REVIEW",
                                  "sourceUrl":"https://example.com/b2","verifiedAt":"2026-12-21T03:00:00Z"}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolution").doesNotExist())
                .andExpect(jsonPath("$.evidence.length()").value(1))
                .andExpect(jsonPath("$.evidence[0].field").value("brightness"))
                .andReturn().getResponse().getContentAsString();
        assertThat(cleared).doesNotContain("https://example.com/r1");

        mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brightness\":99999999999999999999999999}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"thunderboltCount\":9223372036854775808}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usbCCount\":1e30}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"modelFamily\":\"bad\\u0007family\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/laptops/" + id + "/specs")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"evidence":[{"field":"modelFamily","value":"bad\u0000value","sourceType":"REVIEW",
                                 "sourceUrl":"https://example.com/review","verifiedAt":"2026-12-21T00:00:00Z"}]}
                                """))
                .andExpect(status().isBadRequest());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/admin/laptops/" + id).header("Authorization", auth))
                .andExpect(status().isNoContent());
    }

    @Test
    void adminStringsRejectNullAndControlCharactersButAllowLineBreaks() throws Exception {
        long id = create("제어 문자 테스트", 900_000,
                "https://www.coupang.com/vp/products/224?itemId=4&vendorItemId=5", false,
                "Core Ultra 5 125H", "Intel Graphics", 16, 512, 1.2, 14, "Windows 11 Home");
        mvc.perform(post("/api/admin/laptops")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"bad\u0000name","price":900000,
                                 "affiliateUrl":"https://link.coupang.com/a/control-nul"}
                                """))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/laptops")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"bad\u0007name","price":900000,
                                 "affiliateUrl":"https://link.coupang.com/a/control-bel"}
                                """))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/admin/laptops/" + id + "/offer")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"price":900000,"affiliateUrl":"https://link.coupang.com/a/control-offer",
                                 "recommendationReason":"bad\u0007reason"}
                                """))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/laptops/" + id + "/offer-status")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"HELD\",\"note\":\"bad\\u0007note\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/laptops/" + id + "/display-color")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"colorGamut":"sRGB 100%","gamutSourceUrl":"https://example.com/spec",
                                 "evidenceNote":"bad\u0000note"}
                                """))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/laptops/" + id + "/offer-status")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"HELD\",\"note\":\"first line\\nsecond line\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.offerStatusNote").value("first line\nsecond line"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/admin/laptops/" + id).header("Authorization", auth))
                .andExpect(status().isNoContent());
    }

    @Test
    void offerStatusTransitionsAndQualityReportAreExposed() throws Exception {
        long id = create("상태 테스트", 900_000,
                "https://www.coupang.com/vp/products/125?itemId=4&vendorItemId=5", false,
                "Core Ultra 5 125H", "Intel Graphics", 16, 512, 1.2, 14, "Windows 11 Home");
        mvc.perform(put("/api/admin/laptops/" + id + "/offer-status")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SOLD_OUT\",\"note\":\"일시 품절\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.offerStatus").value("SOLD_OUT"))
                .andExpect(jsonPath("$.offerStatusNote").value("일시 품절"));
        mvc.perform(get("/laptops")).andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .content().string(org.hamcrest.Matchers.containsString("상태 테스트")));
        mvc.perform(get("/api/recommendations").param("budget", "1500000")
                        .param("purpose", "DOCUMENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendations.length()").value(0));
        mvc.perform(offerPatch(id, 900_000, "https://link.coupang.com/a/state-check"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.offerStatus").value("AVAILABLE"));
        mvc.perform(put("/api/admin/laptops/" + id + "/offer-status")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"MISMATCH\",\"note\":\"옵션 불일치\"}"))
                .andExpect(status().isOk());
        mvc.perform(offerPatch(id, 900_000, "https://link.coupang.com/a/state-check"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.offerStatus").value("AVAILABLE"));
        mvc.perform(put("/api/admin/laptops/" + id + "/offer-status")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"HELD\",\"note\":\"사양 확인\"}"))
                .andExpect(status().isOk());
        mvc.perform(offerPatch(id, 900_000, "https://link.coupang.com/a/state-check"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.offerStatus").value("HELD"))
                .andExpect(jsonPath("$.offerStatusNote").value("사양 확인"));
        mvc.perform(put("/api/admin/laptops/" + id + "/offer-status")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"NOPE\"}"))
                .andExpect(status().isBadRequest());

        long messy = create("Messy (16GB/512GB)", 100,
                "https://www.coupang.com/vp/products/126", false,
                "MadeUpChip 9", null, null, null, null, null, null);
        mvc.perform(put("/api/admin/laptops/" + messy + "/offer-status")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"HELD\",\"note\":\"확인 필요\"}"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/admin/laptops/" + messy + "/specs")
                        .header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resolution\":\"1920x1200\"}"))
                .andExpect(status().isOk());
        jdbc.update("update laptop set price_checked_at = timestamp with time zone '2020-01-01 00:00:00+00' where id = ?",
                messy);
        jdbc.update("""
                insert into laptop_offer_price_history (laptop_id, affiliate_url, price, captured_at)
                select id, affiliate_url, 200000, current_timestamp from laptop where id = ?
                """, messy);
        long specIssue = create("사양 이상", 900_000,
                "https://www.coupang.com/vp/products/127?itemId=4&vendorItemId=5", false,
                "Core Ultra 5 125H", "Intel Graphics", 16, 512, 0.1, 14, "Windows 11 Home");

        String quality = mvc.perform(get("/api/admin/laptops/quality").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.counts.SPEC_ISSUE").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.counts.UNKNOWN_CHIP").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.counts.STALE_PRICE").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.counts.OPTION_UNVERIFIED").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.counts.OFFER_STATUS").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.counts.NAME_SPEC_MISMATCH").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.counts.PRICE_VOLATILITY").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.counts.MISSING_REQUIRED_SPEC").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.counts.MISSING_EVIDENCE").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andReturn().getResponse().getContentAsString();
        JsonNode report = mapper.readTree(quality);
        assertThat(report.get("total").asInt()).isEqualTo(report.get("issues").size());
        assertThat(quality).contains("\"laptopId\":" + specIssue, "\"code\"", "\"name\"", "\"description\"",
                "\"counts\"");
        assertThat(quality).doesNotContain("recommendationReason");
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder offerPatch(
            long id, int price, String link) {
        return patch("/api/admin/laptops/" + id + "/offer")
                .header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"price\":" + price + ",\"affiliateUrl\":\"" + link + "\"}");
    }

    private record OfferSnapshot(Integer price, Object priceCheckedAt, String affiliateUrl,
                                 String sourceProductUrl, Boolean affiliateActive, String offerStatus) {
    }

    private record EvidenceSnapshot(String field, String value, String sourceType, String sourceUrl,
                                    Object verifiedAt) {
    }

    private OfferSnapshot offerSnapshot(long id) {
        return jdbc.queryForObject("""
                select price, price_checked_at, affiliate_url, source_product_url,
                       affiliate_active, offer_status
                from laptop where id = ?
                """, (rs, rowNum) -> new OfferSnapshot(
                rs.getObject("price", Integer.class),
                rs.getObject("price_checked_at"),
                rs.getString("affiliate_url"),
                rs.getString("source_product_url"),
                rs.getBoolean("affiliate_active"),
                rs.getString("offer_status")), id);
    }

    private int priceHistoryCount(long id) {
        Integer count = jdbc.queryForObject(
                "select count(*) from laptop_offer_price_history where laptop_id = ?", Integer.class, id);
        return count == null ? 0 : count;
    }

    private EvidenceSnapshot evidenceRow(long id, String field) {
        return jdbc.queryForObject("""
                select field, "value" as evidence_value, source_type, source_url, verified_at
                from laptop_spec_evidence where laptop_id = ? and field = ?
                """, (rs, rowNum) -> new EvidenceSnapshot(
                rs.getString("field"),
                rs.getString("evidence_value"),
                rs.getString("source_type"),
                rs.getString("source_url"),
                rs.getObject("verified_at")), id, field);
    }

    private int evidenceCount(long id) {
        Integer count = jdbc.queryForObject(
                "select count(*) from laptop_spec_evidence where laptop_id = ?", Integer.class, id);
        return count == null ? 0 : count;
    }

    private void insertEvidence(long id, String field, String value, String sourceUrl) {
        jdbc.update("""
                insert into laptop_spec_evidence (laptop_id, field, "value", source_type, source_url, verified_at)
                values (?, ?, ?, 'MANUFACTURER', ?, timestamp with time zone '2026-12-20 03:00:00+00')
                """, id, field, value, sourceUrl);
    }

    private JsonNode qualityReport() throws Exception {
        String body = mvc.perform(get("/api/admin/laptops/quality").header("Authorization", auth))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body);
    }

    private JsonNode dailyRecommendations() throws Exception {
        String body = mvc.perform(get("/api/recommendations")
                        .param("budget", "1000000")
                        .param("purpose", "DOCUMENT")
                        .param("carry", "DAILY"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body);
    }

    private static int excludedCount(JsonNode report, String code) {
        for (JsonNode excluded : report.get("excluded")) {
            if (code.equals(excluded.get("code").asText())) {
                return excluded.get("count").asInt();
            }
        }
        return 0;
    }

    private static boolean containsRecommendationId(JsonNode report, long id) {
        for (JsonNode recommendation : report.get("recommendations")) {
            if (recommendation.get("id").asLong() == id) {
                return true;
            }
        }
        return false;
    }

    private static List<JsonNode> issuesFor(JsonNode report, long laptopId) {
        List<JsonNode> issues = new ArrayList<>();
        for (JsonNode issue : report.get("issues")) {
            if (issue.get("laptopId").asLong() == laptopId) {
                issues.add(issue);
            }
        }
        return issues;
    }

    private static JsonNode issueWithCode(List<JsonNode> issues, String code) {
        for (JsonNode issue : issues) {
            if (code.equals(issue.get("code").asText())) {
                return issue;
            }
        }
        return null;
    }

    private long create(String name, int price, String sourceUrl, boolean unused,
                        String cpu, String gpu, Integer ram, Integer storage, Double weight,
                        Integer screen, String os) throws Exception {
        StringBuilder body = new StringBuilder();
        String manufacturer = Manufacturer.fromProductName(name).map(Enum::name).orElse("SAMSUNG");
        body.append("{\"name\":\"").append(name).append("\",\"manufacturer\":\"").append(manufacturer)
                .append("\",\"price\":").append(price)
                .append(",\"affiliateUrl\":\"https://link.coupang.com/a/")
                .append(UUID.randomUUID()).append("\",\"sourceProductUrl\":\"").append(sourceUrl).append("\"");
        if (cpu != null) body.append(",\"cpu\":\"").append(cpu).append("\"");
        if (gpu != null) body.append(",\"graphicsType\":\"").append(gpu).append("\"");
        if (ram != null) body.append(",\"ramSize\":").append(ram);
        if (storage != null) body.append(",\"storageCapacity\":").append(storage);
        if (weight != null) body.append(",\"weight\":").append(weight);
        if (screen != null) body.append(",\"screenSize\":").append(screen);
        if (os != null) body.append(",\"os\":\"").append(os).append("\"");
        body.append("}");
        String response = mvc.perform(post("/api/admin/laptops")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.toString()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(response).get("id").asLong();
    }
}
