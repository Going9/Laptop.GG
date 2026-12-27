package going9.laptopgg.ai;

import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.OsChoice;
import going9.laptopgg.recommendation.Priority;
import going9.laptopgg.recommendation.Purpose;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class NeedsTemplatePreviewTest {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    @Test
    void previewCallsCurrentThenTemplateWithoutCacheOrVisitorLimitAndKeepsCurrentRequestBody() throws Exception {
        String currentJson = AiTestSupport.needsJson(
                1_200_000, "DOCUMENT", "[\"LIGHT_GAME\"]", "DAILY", null, null,
                null, null, null);
        AtomicReference<String> templateJson = new AtomicReference<>(templateJson(emptyTemplate()));
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request -> {
            JsonNode properties = request.json().at("/response_format/json_schema/schema/properties");
            return AiTestSupport.chatResponse(properties.has("budget") ? templateJson.get() : currentJson);
        })) {
            for (int i = 0; i < 10; i++) {
                assertThat(fixture.limiter.tryAcquire("admin-preview")).isTrue();
            }
            NeedsTemplatePreviewService service = new NeedsTemplatePreviewService(fixture.client);
            NeedsTemplatePreviewResponse first = service.preview("예산 120만원 대학생 롤");

            assertThat(fixture.model.calls()).isEqualTo(2);
            String expectedBody;
            try (var stream = getClass().getResourceAsStream("/ai/request-body.json")) {
                assertThat(stream).isNotNull();
                expectedBody = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            }
            AiTestSupport.RecordedRequest currentRequest = fixture.model.requests().get(0);
            assertThat(MAPPER.readTree(currentRequest.body())).isEqualTo(MAPPER.readTree(expectedBody));

            JsonNode templateRequest = MAPPER.readTree(fixture.model.requests().get(1).body());
            JsonNode schema = templateRequest.at("/response_format/json_schema/schema");
            assertThat(templateRequest.at("/response_format/json_schema/strict").asBoolean()).isTrue();
            assertThat(schema.get("additionalProperties").asBoolean()).isFalse();
            assertThat(templateRequest.at("/response_format/json_schema/schema/properties/purpose/enum").toString())
                    .contains("DOCUMENT", "CODING", "CAD_3D");
            assertThat(templateRequest.at("/response_format/json_schema/schema/properties/flexible/items/enum").toString())
                    .contains("weight", "screen");

            assertThat(first.current().durationMs()).isGreaterThanOrEqualTo(0L);
            assertThat(first.template().durationMs()).isGreaterThanOrEqualTo(0L);
            assertThat(first.current().result().budgetWon()).isEqualTo(1_200_000);
            assertThat(first.template().result().budget()).isNull();
            assertThat(first.template().result().must()).isEmpty();
            assertThat(first.dropped()).isEmpty();

            service.preview("예산 120만원 대학생 롤");
            assertThat(fixture.model.calls()).isEqualTo(4);

            List<AiUsageStore.UsageRow> rows = fixture.store.usageByFeatureBetween(
                    AiText.seoulToday(fixture.clock), AiText.seoulToday(fixture.clock));
            assertThat(rows).extracting(AiUsageStore.UsageRow::feature)
                    .containsExactly("needs", "needs_template");
            assertThat(rows).allMatch(row -> row.calls() == 2);
        }
    }

    @Test
    void validatesAndKeepsCompleteTemplate() {
        String text = "예산 100만원대 초반, 문서 작업과 가볍게 코딩도 해요. 매일 들고 다니고 윈도우 설치된 걸로, "
                + "윈도우 라이선스 있어요. 충전기 들고 다녀요. 성능 우선, 무게 1kg 초반, 램 16GB, "
                + "램 증설 가능, 저장 공간 1TB, 화면 14인치, 가능하면 무게는 여유 있어요. 브랜드와 터치도 신경 써요.";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                1_300_000, "DOCUMENT", List.of("CODING"), "DAILY", List.of("WINDOWS_PREINSTALLED"),
                true, true, "PERFORMANCE", 1.3, 16, true, 1024, 14, 14,
                List.of("weight"), List.of("브랜드", "터치"));
        NeedsTemplateResult result = runTemplate(text, draft).result();
        assertThat(result.budget()).isEqualTo(1_300_000);
        assertThat(result.purpose()).isEqualTo(Purpose.DOCUMENT);
        assertThat(result.also()).containsExactly(Purpose.CODING);
        assertThat(result.carry()).isEqualTo(Carry.DAILY);
        assertThat(result.os()).containsExactly(OsChoice.WINDOWS_PREINSTALLED);
        assertThat(result.license()).isTrue();
        assertThat(result.charger()).isTrue();
        assertThat(result.priority()).isEqualTo(Priority.PERFORMANCE);
        assertThat(result.maxWeight()).isEqualTo(1.3);
        assertThat(result.minRam()).isEqualTo(16);
        assertThat(result.ramUpgrade()).isTrue();
        assertThat(result.minStorage()).isEqualTo(1024);
        assertThat(result.minScreen()).isEqualTo(14);
        assertThat(result.maxScreen()).isEqualTo(14);
        assertThat(result.flexible()).containsExactly("weight");
        assertThat(result.unsupported()).containsExactly("브랜드", "터치");
        assertThat(result.must()).containsExactly("ram", "ramUpgrade", "storage", "screen");
    }

    @Test
    void dropsOutOfRangeValues() {
        String text = "예산 100만원, 무게 1kg, 램 16GB, 저장 공간 512GB, 화면 14인치";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                25_000_000, null, List.of(), null, List.of(), null, null, null,
                6.0, 2, null, 64, 30, 30, List.of(), List.of());
        NeedsTemplateValidator.Validation validation = NeedsTemplateValidator.validate(text, draft);
        NeedsTemplateResult result = validation.result();
        assertThat(result.budget()).isNull();
        assertThat(result.maxWeight()).isNull();
        assertThat(result.minRam()).isNull();
        assertThat(result.minStorage()).isNull();
        assertThat(result.minScreen()).isNull();
        assertThat(result.maxScreen()).isNull();
        assertThat(validation.dropped())
                .extracting(NeedsTemplatePreviewResponse.DroppedValue::field)
                .containsExactly("budget", "maxWeight", "minRam", "minStorage", "minScreen", "maxScreen");
    }

    @Test
    void dropsInRangeNumbersThatHaveNoEvidenceInSentence() {
        String text = "예산 100만원, 문서 작업, 무게 1kg, 램 16GB, 저장 공간 512GB, 화면 14인치";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                2_500_000, "DOCUMENT", List.of(), null, List.of(), null, null, null,
                2.0, 64, null, 256, 15, 18, List.of(), List.of());
        NeedsTemplateValidator.Validation validation = NeedsTemplateValidator.validate(text, draft);
        NeedsTemplateResult result = validation.result();
        assertThat(result.budget()).isNull();
        assertThat(result.maxWeight()).isNull();
        assertThat(result.minRam()).isNull();
        assertThat(result.minStorage()).isNull();
        assertThat(result.minScreen()).isNull();
        assertThat(result.maxScreen()).isNull();
        assertThat(validation.dropped())
                .extracting(NeedsTemplatePreviewResponse.DroppedValue::field)
                .containsExactly("budget", "maxWeight", "minRam", "minStorage", "minScreen", "maxScreen");
    }

    @Test
    void acceptsKoreanNumbersWithUnits() {
        String text = "예산 백오십만원, 램 삼십이 기가, 문서 작업";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                1_500_000, "DOCUMENT", List.of(), null, List.of(), null, null, null,
                null, 32, null, null, null, null, List.of(), List.of());
        NeedsTemplateValidator.Validation validation = NeedsTemplateValidator.validate(text, draft);
        assertThat(validation.result().budget()).isEqualTo(1_500_000);
        assertThat(validation.result().minRam()).isEqualTo(32);
        assertThat(validation.dropped()).isEmpty();
    }

    @Test
    void excludesFlexibleConditionsFromMust() {
        String text = "무게 1.3kg, 램 16GB, 램 증설 가능, 저장 공간 512GB, 화면 14인치";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                null, null, List.of(), null, List.of(), null, null, null,
                1.3, 16, true, 512, 14, 14, List.of("weight", "screen", "ram"), List.of());
        NeedsTemplateResult result = NeedsTemplateValidator.validate(text, draft).result();
        assertThat(result.flexible()).containsExactly("weight", "screen", "ram");
        assertThat(result.must()).containsExactly("ramUpgrade", "storage");
    }

    @Test
    void filtersUnsupportedPhrasesNotPresentInSentence() {
        String text = "가벼운 문서 작업, 브랜드는 삼성";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                null, null, List.of(), null, List.of(), null, null, null,
                null, null, null, null, null, null, List.of(),
                List.of("가벼운", "브랜드", "삼성", "색상", "소음"));
        NeedsTemplateValidator.Validation validation = NeedsTemplateValidator.validate(text, draft);
        assertThat(validation.result().unsupported()).containsExactly("가벼운", "브랜드", "삼성");
        assertThat(validation.dropped())
                .extracting(NeedsTemplatePreviewResponse.DroppedValue::field,
                        NeedsTemplatePreviewResponse.DroppedValue::value)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("unsupported", "색상"),
                        org.assertj.core.groups.Tuple.tuple("unsupported", "소음"));
    }

    private static NeedsTemplateValidator.Validation runTemplate(String text, NeedsTemplateDraft draft) {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request -> {
            JsonNode properties = request.json().at("/response_format/json_schema/schema/properties");
            if (properties.has("budget")) {
                return AiTestSupport.chatResponse(templateJson(draft));
            }
            return AiTestSupport.chatResponse(AiTestSupport.emptyNeedsJson());
        })) {
            NeedsTemplatePreviewService service = new NeedsTemplatePreviewService(fixture.client);
            NeedsTemplatePreviewResponse response = service.preview(text);
            return new NeedsTemplateValidator.Validation(response.template().result(), response.dropped());
        }
    }

    private static String templateJson(NeedsTemplateDraft draft) {
        return MAPPER.writeValueAsString(draft);
    }

    private static NeedsTemplateDraft emptyTemplate() {
        return new NeedsTemplateDraft(
                null, null, List.of(), null, List.of(), null, null, null,
                null, null, null, null, null, null, List.of(), List.of());
    }
}
