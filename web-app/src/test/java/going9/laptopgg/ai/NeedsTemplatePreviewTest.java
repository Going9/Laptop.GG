package going9.laptopgg.ai;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class NeedsTemplatePreviewTest {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final NeedsTemplateCatalog CATALOG = new NeedsTemplateCatalog();

    @Test
    void buildsCompleteTemplateFromCategoryBudgetAndUserMust() {
        String text = "대학생이고 예산 150만원이에요. 무게는 1.2kg이면 좋겠어요.";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "STUDENT", List.of(),
                new NeedsTemplateDraft.BudgetDraft(1_500_000, "예산 150만원"),
                List.of(new NeedsTemplateDraft.ChangeDraft("weight", "1.2", "MUST", "무게는 1.2kg이면 좋겠어요")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.template().category()).isEqualTo("STUDENT");
        assertThat(response.template().also()).isEmpty();
        assertThat(response.template().budget()).isEqualTo(1_500_000);
        assertThat(response.template().unmatched()).isEmpty();
        assertThat(response.template().asWeight()).isEqualTo("HIGH");
        assertThat(response.template().fields()).hasSize(CATALOG.fields().size());
        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded()).isEmpty();
        assertThat(response.raw().category()).isEqualTo("STUDENT");

        NeedsTemplateResult.FieldValue carry = field(response, "carry");
        assertThat(carry.must()).isEqualTo("DAILY");
        assertThat(carry.want()).isNull();
        assertThat(carry.source()).isEqualTo("CATEGORY");
        NeedsTemplateResult.FieldValue os = field(response, "os");
        assertThat(os.must()).isEqualTo(List.of("WINDOWS_PREINSTALLED"));
        assertThat(os.source()).isEqualTo("CATEGORY");
        assertThat(number(field(response, "cpuTier").must())).isEqualTo(2.0);
        assertThat(field(response, "ram").must()).isNull();
        assertThat(number(field(response, "ram").want())).isEqualTo(16.0);
        assertThat(field(response, "ram").source()).isEqualTo("CATEGORY");
        assertThat(number(field(response, "weight").must())).isEqualTo(1.2);
        assertThat(field(response, "weight").want()).isNull();
        assertThat(field(response, "weight").source()).isEqualTo("USER_MUST");
        assertThat(number(field(response, "storage").want())).isEqualTo(512.0);
        assertThat(field(response, "storage").source()).isEqualTo("CATEGORY");
        assertThat(number(field(response, "battery").want())).isEqualTo(55.0);
        assertThat(field(response, "usbC").want()).isEqualTo(true);
        assertThat(field(response, "asTier").want()).isEqualTo(2L);
        assertThat(field(response, "license").must()).isNull();
        assertThat(field(response, "license").want()).isNull();
        assertThat(field(response, "license").source()).isNull();
    }

    @Test
    void dropsChangeWhoseQuoteIsNotInSentenceAndKeepsRaw() {
        String text = "코딩을 해요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "DEVELOPER", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("priority", "PERFORMANCE", "MUST", "성능이 최고예요")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(field(response, "priority").must()).isNull();
        assertThat(field(response, "priority").source()).isNull();
        assertThat(response.dropped())
                .extracting(NeedsTemplatePreviewResponse.Dropped::field,
                        NeedsTemplatePreviewResponse.Dropped::reason)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("priority", "QUOTE_NOT_IN_SENTENCE"));
        assertThat(response.raw().changes()).hasSize(1);
        assertThat(response.raw().changes().get(0).quote()).isEqualTo("성능이 최고예요");
    }

    @Test
    void acceptsQuoteDifferingOnlyByWhitespaceAndCase() {
        String text = "가볍게 Portable 로 쓰고 싶어요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("priority", "PORTABILITY", "MUST", "가볍게PORTABLE로쓰고싶어요")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(field(response, "priority").must()).isEqualTo("PORTABILITY");
        assertThat(field(response, "priority").want()).isNull();
        assertThat(field(response, "priority").source()).isEqualTo("USER_MUST");
    }

    @Test
    void downgradesNumericFieldToWantWhenQuoteHasNoNumber() {
        String text = "가벼우면 좋겠어요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("weight", "1.3", "MUST", "가벼우면 좋겠어요")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded())
                .extracting(NeedsTemplatePreviewResponse.Downgraded::field,
                        NeedsTemplatePreviewResponse.Downgraded::reason)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("weight", "QUOTE_NUMBER_MISSING"));
        assertThat(field(response, "weight").must()).isNull();
        assertThat(number(field(response, "weight").want())).isEqualTo(1.3);
        assertThat(field(response, "weight").source()).isEqualTo("USER_WANT");
        assertThat(response.raw().changes().get(0).level()).isEqualTo("MUST");
    }

    @Test
    void comparesTbAndManwonQuotesAgainstNumbers() {
        String text = "저장 공간 1TB, 예산 150만원이에요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "STUDENT", List.of(),
                new NeedsTemplateDraft.BudgetDraft(1_500_000, "예산 150만원"),
                List.of(new NeedsTemplateDraft.ChangeDraft("storage", "1024", "MUST", "저장 공간 1TB")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded()).isEmpty();
        assertThat(response.template().budget()).isEqualTo(1_500_000);
        assertThat(number(field(response, "storage").must())).isEqualTo(1024.0);
        assertThat(field(response, "storage").want()).isNull();
        assertThat(field(response, "storage").source()).isEqualTo("USER_MUST");
    }

    @Test
    void dropsOutOfRangeAndInvalidEnumValues() {
        String text = "무게 9kg, 우선순위 FAST, 문서 작업";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("weight", "9", "MUST", "무게 9kg"),
                        new NeedsTemplateDraft.ChangeDraft("priority", "FAST", "MUST", "우선순위 FAST")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped())
                .extracting(NeedsTemplatePreviewResponse.Dropped::field,
                        NeedsTemplatePreviewResponse.Dropped::reason)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("weight", "OUT_OF_RANGE"),
                        org.assertj.core.groups.Tuple.tuple("priority", "INVALID_VALUE"));
        assertThat(field(response, "weight").must()).isNull();
        assertThat(number(field(response, "weight").want())).isEqualTo(1.6);
        assertThat(field(response, "weight").source()).isEqualTo("CATEGORY");
        assertThat(field(response, "priority").must()).isNull();
        assertThat(field(response, "priority").source()).isNull();
    }

    @Test
    void mergesAlsoCategoriesWithHarderThresholdsAndPrimaryValues() {
        String text = "개발하고 게임도 하고 가끔 출장도 가요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "DEVELOPER", List.of("HEAVY_GAME", "COMMUTER"), null, List.of(), List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.template().also()).containsExactly("HEAVY_GAME", "COMMUTER");
        assertThat(field(response, "carry").must()).isEqualTo("SOMETIMES");
        assertThat(field(response, "os").must()).isEqualTo(List.of("WINDOWS_PREINSTALLED"));
        assertThat(response.template().asWeight()).isEqualTo("NORMAL");
        assertThat(number(field(response, "cpuTier").must())).isEqualTo(2.0);
        assertThat(number(field(response, "ram").must())).isEqualTo(16.0);
        assertThat(number(field(response, "gpuTier").must())).isEqualTo(3.0);
        assertThat(number(field(response, "weight").must())).isEqualTo(1.4);
        assertThat(number(field(response, "weight").want())).isEqualTo(1.2);
        assertThat(number(field(response, "storage").want())).isEqualTo(1024.0);
        assertThat(number(field(response, "battery").want())).isEqualTo(65.0);
        assertThat(number(field(response, "gpuTier").want())).isEqualTo(4.0);
        assertThat(number(field(response, "refreshRate").want())).isEqualTo(144.0);
        assertThat(number(field(response, "ram").want())).isEqualTo(32.0);
        assertThat(field(response, "gpuTier").source()).isEqualTo("CATEGORY");
    }

    @Test
    void dropsAlsoCategoryWithSamePurposeAsPrimaryCategory() {
        String text = "이동 많은 직장인이고 사무실에서도 일해요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "COMMUTER", List.of("OFFICE", "LIGHT_GAME"), null, List.of(), List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.template().also()).containsExactly("LIGHT_GAME");
        assertThat(field(response, "screenMin").must()).isNull();
        assertThat(field(response, "screenMin").want()).isNull();
    }

    @Test
    void userMustClearsBothCategoryMustAndWant() {
        String text = "무게는 1.3kg까지 괜찮아요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "COMMUTER", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("weight", "1.3", "MUST", "무게는 1.3kg까지 괜찮아요")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded()).isEmpty();
        assertThat(number(field(response, "weight").must())).isEqualTo(1.3);
        assertThat(field(response, "weight").want()).isNull();
        assertThat(field(response, "weight").source()).isEqualTo("USER_MUST");
    }

    @Test
    void categoryNullBuildsTemplateFromUserChangesOnly() {
        String text = "가벼운 편이 좋아요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                null, List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("priority", "PORTABILITY", "MUST", "가벼운 편이 좋아요")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.template().category()).isNull();
        assertThat(response.template().also()).isEmpty();
        assertThat(response.template().asWeight()).isNull();
        assertThat(response.template().fields()).hasSize(CATALOG.fields().size());
        assertThat(field(response, "priority").must()).isEqualTo("PORTABILITY");
        assertThat(field(response, "priority").source()).isEqualTo("USER_MUST");
        assertThat(field(response, "carry").must()).isNull();
        assertThat(field(response, "carry").want()).isNull();
        assertThat(field(response, "cpuTier").must()).isNull();
    }

    @Test
    void sendsFinalPromptAndTemplateSchemaWithSingleCall() throws Exception {
        NeedsTemplateDraft templateDraft = new NeedsTemplateDraft(
                "STUDENT", List.of(),
                new NeedsTemplateDraft.BudgetDraft(1_200_000, "예산 120만원"),
                List.of(), List.of());
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                AiTestSupport.chatResponse(MAPPER.writeValueAsString(templateDraft)))) {
            for (int i = 0; i < 10; i++) {
                assertThat(fixture.limiter.tryAcquire("admin-preview")).isTrue();
            }
            NeedsTemplatePreviewService service = new NeedsTemplatePreviewService(fixture.client, CATALOG);
            NeedsTemplatePreviewResponse first = service.preview("예산 120만원 대학생 롤");

            assertThat(fixture.model.calls()).isEqualTo(1);
            JsonNode templateRequest = MAPPER.readTree(fixture.model.requests().get(0).body());
            assertThat(templateRequest.get("max_completion_tokens").asInt()).isEqualTo(800);
            JsonNode jsonSchema = templateRequest.at("/response_format/json_schema");
            assertThat(jsonSchema.get("strict").asBoolean()).isTrue();
            JsonNode schema = jsonSchema.get("schema");
            assertThat(schema.get("additionalProperties").asBoolean()).isFalse();
            assertThat(schema.get("properties").get("changes").get("items").get("properties")
                    .get("field").get("enum").toString()).contains("ram", "weight", "carry");
            assertThat(schema.get("properties").get("category").get("enum").toString())
                    .contains("STUDENT", "DEVELOPER");
            String systemPrompt = templateRequest.at("/messages/0/content").asString();
            assertThat(systemPrompt)
                    .startsWith("노트북 추천 사이트에서 사용자의 문장을 읽고 조건 양식을 채운다.")
                    .contains("\"fields\"")
                    .contains("\"categories\"")
                    .contains("대학생 과제")
                    .contains("하는 일을 말하지 않고 직업이나 전공만 말했으면 그 사람이 노트북으로 주로 할 일로 고른다.")
                    .contains("싫다고 한 운영체제나 제조사는 원하는 값으로 넣지 않는다.")
                    .contains("싫은 제조사는 brandExclude에만 넣는다.")
                    .contains("양보한다는 말은 그 말이 붙은 조건에만 적용한다.")
                    .contains("어느 쪽이든 괜찮다고 한 운영체제는 모두 넣는다.")
                    .contains("꼭 필요한 값과 더 바라는 값을 따로 말했으면 MUST와 WANT 두 항목으로 넣는다.")
                    .doesNotContain("가장 가까운 카테고리를 고른 다음")
                    .doesNotContain("quoteWords")
                    .doesNotContain("씨피유")
                    .doesNotContain("\"label\"")
                    .doesNotContain("\"options\"");

            assertThat(first.templateMs()).isGreaterThanOrEqualTo(0L);
            assertThat(first.template().category()).isEqualTo("STUDENT");
            assertThat(first.template().budget()).isEqualTo(1_200_000);
            assertThat(first.raw()).isNotNull();
            assertThat(first.dropped()).isEmpty();
            assertThat(first.downgraded()).isEmpty();

            service.preview("예산 120만원 대학생 롤");
            assertThat(fixture.model.calls()).isEqualTo(2);
            List<AiUsageStore.UsageRow> rows = fixture.store.usageByFeatureBetween(
                    AiText.seoulToday(fixture.clock), AiText.seoulToday(fixture.clock));
            assertThat(rows).extracting(AiUsageStore.UsageRow::feature)
                    .containsExactly("needs_template");
            assertThat(rows).allMatch(row -> row.calls() == 2);
        }
    }

    @Test
    void treatsTeraAndTeraByteUnitsAsTb() {
        for (String quote : List.of("ssd 1테라 이상", "저장 공간 1테라바이트")) {
            String text = quote + "이면 좋아요";
            NeedsTemplateDraft draft = new NeedsTemplateDraft(
                    "STUDENT", List.of(), null,
                    List.of(new NeedsTemplateDraft.ChangeDraft("storage", "1024", "MUST", quote)),
                    List.of());
            NeedsTemplatePreviewResponse response = preview(text, draft);

            assertThat(response.dropped()).isEmpty();
            assertThat(response.downgraded()).isEmpty();
            assertThat(number(field(response, "storage").must())).isEqualTo(1024.0);
            assertThat(field(response, "storage").want()).isNull();
            assertThat(field(response, "storage").source()).isEqualTo("USER_MUST");
        }
    }

    @Test
    void floorsQuoteNumbersWhenValidatingScreenSize() {
        String text = "화면은 13.3인치 이상 15.6인치 이하";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                null, List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("screenMin", "13", "MUST", "13.3인치"),
                        new NeedsTemplateDraft.ChangeDraft("screenMax", "15", "MUST", "15.6인치")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded()).isEmpty();
        assertThat(number(field(response, "screenMin").must())).isEqualTo(13.0);
        assertThat(field(response, "screenMin").want()).isNull();
        assertThat(field(response, "screenMin").source()).isEqualTo("USER_MUST");
        assertThat(number(field(response, "screenMax").must())).isEqualTo(15.0);
        assertThat(field(response, "screenMax").want()).isNull();
        assertThat(field(response, "screenMax").source()).isEqualTo("USER_MUST");
    }

    @Test
    void keepsBothMustAndWantForSameFieldRegardlessOfOrder() {
        String text = "16GB는 꼭, 32GB면 더 좋고";
        NeedsTemplateDraft.ChangeDraft must = new NeedsTemplateDraft.ChangeDraft("ram", "16", "MUST", "16GB는 꼭");
        NeedsTemplateDraft.ChangeDraft want = new NeedsTemplateDraft.ChangeDraft("ram", "32", "WANT", "32GB면 더 좋고");
        for (List<NeedsTemplateDraft.ChangeDraft> changes : List.of(List.of(want, must), List.of(must, want))) {
            NeedsTemplateDraft draft = new NeedsTemplateDraft(null, List.of(), null, changes, List.of());
            NeedsTemplatePreviewResponse response = preview(text, draft);

            assertThat(response.dropped()).isEmpty();
            assertThat(response.downgraded()).isEmpty();
            assertThat(number(field(response, "ram").must())).isEqualTo(16.0);
            assertThat(number(field(response, "ram").want())).isEqualTo(32.0);
            assertThat(field(response, "ram").source()).isEqualTo("USER_MUST");
        }
    }

    @Test
    void schemaOmitsMaxItemsWhileServerStillCapsLists() {
        String schema = CATALOG.schemaJson();
        assertThat(MAPPER.readTree(schema).toString()).doesNotContain("maxItems");

        String text = "대학생 게임 코딩 사진 영상 이동 하나 둘둘 셋셋 넷넷 다섯 여섯";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "STUDENT", List.of("OFFICE", "LIGHT_GAME", "HEAVY_GAME", "DEVELOPER"), null,
                List.of(), List.of("하나", "둘둘", "셋셋", "넷넷", "다섯", "여섯"));
        NeedsTemplatePreviewResponse response = preview(text, draft);
        assertThat(response.template().also()).containsExactly("LIGHT_GAME", "HEAVY_GAME", "DEVELOPER");
        assertThat(response.template().unmatched()).hasSize(5);
    }

    @Test
    void usesChipTableTierWhenQuoteNamesGraphicsCard() {
        String text = "RTX 4050급 이상이면 좋겠어요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                null, List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("gpuTier", "4", "MUST", "RTX 4050급 이상")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded()).isEmpty();
        assertThat(field(response, "gpuTier").must()).isEqualTo(3L);
        assertThat(field(response, "gpuTier").want()).isNull();
        assertThat(field(response, "gpuTier").source()).isEqualTo("USER_MUST");
        assertThat(response.raw().changes().get(0).value()).isEqualTo("4");
    }

    @Test
    void floorsScreenSizeValuesToWholeNumbers() {
        String text = "13.3인치 이상 15.6인치 이하";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                null, List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("screenMin", "13.3", "MUST", "13.3인치"),
                        new NeedsTemplateDraft.ChangeDraft("screenMax", "15.6", "MUST", "15.6인치")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded()).isEmpty();
        assertThat(field(response, "screenMin").must()).isEqualTo(13L);
        assertThat(field(response, "screenMin").want()).isNull();
        assertThat(field(response, "screenMin").source()).isEqualTo("USER_MUST");
        assertThat(field(response, "screenMax").must()).isEqualTo(15L);
        assertThat(field(response, "screenMax").want()).isNull();
        assertThat(field(response, "screenMax").source()).isEqualTo("USER_MUST");
    }

    @Test
    void acceptsWeightWithinQuotedRangeWordBand() {
        Map<String, Double> cases = Map.of(
                "1kg 초반이어야 해요", 1.3,
                "1kg 중반이어야 해요", 1.6,
                "1kg 후반이어야 해요", 1.8,
                "1kg대면 좋아요", 1.3);
        for (Map.Entry<String, Double> entry : cases.entrySet()) {
            String quote = entry.getKey();
            double value = entry.getValue();
            NeedsTemplateDraft draft = new NeedsTemplateDraft(
                    null, List.of(), null,
                    List.of(new NeedsTemplateDraft.ChangeDraft(
                            "weight", String.valueOf(value), "MUST", quote)),
                    List.of());
            NeedsTemplatePreviewResponse response = preview(quote, draft);

            assertThat(response.dropped()).isEmpty();
            assertThat(response.downgraded()).isEmpty();
            assertThat(number(field(response, "weight").must())).isEqualTo(value);
            assertThat(field(response, "weight").want()).isNull();
            assertThat(field(response, "weight").source()).isEqualTo("USER_MUST");
        }
    }

    @Test
    void addsPreinstalledWindowsWhenSelfInstallRequested() {
        String text = "윈도우는 직접 설치할 수 있어요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                null, List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft(
                        "os", "WINDOWS_SELF_INSTALL", "MUST", "윈도우는 직접 설치할 수 있어요")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded()).isEmpty();
        assertThat((List<String>) field(response, "os").must())
                .containsExactlyInAnyOrder("WINDOWS_SELF_INSTALL", "WINDOWS_PREINSTALLED");
        assertThat(field(response, "os").want()).isNull();
        assertThat(field(response, "os").source()).isEqualTo("USER_MUST");
    }

    @Test
    void usesCustomInstructionsForThisPreviewAndKeepsCatalogSuffix() throws Exception {
        NeedsTemplateDraft templateDraft = new NeedsTemplateDraft(
                "STUDENT", List.of(), null, List.of(), List.of());
        String custom = "이번 시험만 쓰는 지시문\n두 번째 줄";
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                AiTestSupport.chatResponse(MAPPER.writeValueAsString(templateDraft)))) {
            NeedsTemplatePreviewService service = new NeedsTemplatePreviewService(fixture.client, CATALOG);
            NeedsTemplatePreviewResponse response = service.preview("예산 120만원 대학생", custom);

            assertThat(fixture.model.calls()).isEqualTo(1);
            JsonNode templateRequest = MAPPER.readTree(fixture.model.requests().get(0).body());
            String systemPrompt = templateRequest.at("/messages/0/content").asString();
            assertThat(systemPrompt).startsWith(custom + "\n");
            assertThat(systemPrompt)
                    .contains("\"fields\"", "\"categories\"", "대학생 과제")
                    .doesNotContain("노트북 추천 사이트에서 사용자의 문장을 읽고 조건 양식을 채운다.");
            assertThat(response.template().category()).isEqualTo("STUDENT");
            assertThat(response.templateMs()).isGreaterThanOrEqualTo(0L);
        }
    }

    @Test
    void rejectsInstructionsLongerThanEightThousandCharacters() {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                AiTestSupport.chatResponse("{}"))) {
            NeedsTemplatePreviewService service = new NeedsTemplatePreviewService(fixture.client, CATALOG);
            assertThat(org.assertj.core.api.Assertions.assertThatThrownBy(
                            () -> service.preview("대학생", "가".repeat(8_001)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("8000"));
            assertThat(fixture.model.calls()).isZero();
        }
    }

    @Test
    void splitsMultipleListValuesByCommaAndSlash() {
        String text = "윈도우 직접 설치, 맥도 좋아요. 삼성/LG. HP,DELL";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                null, List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("os", "WINDOWS_SELF_INSTALL,MACOS", "MUST",
                                "윈도우 직접 설치, 맥도 좋아요"),
                        new NeedsTemplateDraft.ChangeDraft("brandInclude", "SAMSUNG/LG", "MUST", "삼성/LG"),
                        new NeedsTemplateDraft.ChangeDraft("brandExclude", "HP,DELL", "MUST", "HP,DELL")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded()).isEmpty();
        assertThat((List<String>) field(response, "os").must())
                .containsExactlyInAnyOrder("WINDOWS_SELF_INSTALL", "WINDOWS_PREINSTALLED", "MACOS");
        assertThat((List<String>) field(response, "brandInclude").must())
                .containsExactly("SAMSUNG", "LG");
        assertThat(field(response, "brandInclude").want()).isNull();
        assertThat(field(response, "brandInclude").source()).isEqualTo("USER_MUST");
        assertThat((List<String>) field(response, "brandExclude").must())
                .containsExactly("HP", "DELL");
        assertThat(field(response, "brandExclude").want()).isNull();
        assertThat(field(response, "brandExclude").source()).isEqualTo("USER_MUST");
    }

    @Test
    void dropsMeaninglessMinimumValuesIncludingZeroGpuTier() {
        String text = "용량은 안 따져요. GPU도 상관없어요.";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                null, List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("storage", "128", "MUST", "용량은 안 따져요"),
                        new NeedsTemplateDraft.ChangeDraft("gpuTier", "0", "MUST", "GPU도 상관없어요")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped())
                .extracting(NeedsTemplatePreviewResponse.Dropped::field,
                        NeedsTemplatePreviewResponse.Dropped::reason)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("storage", "MEANINGLESS_VALUE"),
                        org.assertj.core.groups.Tuple.tuple("gpuTier", "MEANINGLESS_VALUE"));
        assertThat(response.downgraded()).isEmpty();
        assertThat(field(response, "storage").must()).isNull();
        assertThat(field(response, "storage").want()).isNull();
        assertThat(field(response, "gpuTier").must()).isNull();
        assertThat(field(response, "gpuTier").want()).isNull();
    }

    @Test
    void guessesTierMustWithoutQuoteWordOnlyWhenStricterOrNoCategoryBaseline() {
        NeedsTemplateDraft stricter = new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("cpuTier", "4", "MUST", "공부해요")),
                List.of());
        NeedsTemplatePreviewResponse kept = preview("공부해요", stricter);
        assertThat(kept.dropped()).isEmpty();
        assertThat(kept.downgraded())
                .extracting(NeedsTemplatePreviewResponse.Downgraded::field,
                        NeedsTemplatePreviewResponse.Downgraded::reason)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("cpuTier", "QUOTE_WORD_MISSING"));
        assertThat(number(field(kept, "cpuTier").must())).isEqualTo(2.0);
        assertThat(number(field(kept, "cpuTier").want())).isEqualTo(4.0);
        assertThat(field(kept, "cpuTier").source()).isEqualTo("CATEGORY");

        NeedsTemplateDraft noBaseline = new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("gpuTier", "3", "MUST", "공부해요")),
                List.of());
        NeedsTemplatePreviewResponse keptGpu = preview("공부해요", noBaseline);
        assertThat(keptGpu.dropped()).isEmpty();
        assertThat(field(keptGpu, "gpuTier").must()).isNull();
        assertThat(number(field(keptGpu, "gpuTier").want())).isEqualTo(3.0);
        assertThat(field(keptGpu, "gpuTier").source()).isEqualTo("CATEGORY");

        NeedsTemplateDraft equalToCategoryWant = new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("asTier", "2", "MUST", "좋아요")),
                List.of());
        NeedsTemplatePreviewResponse droppedAs = preview("좋아요", equalToCategoryWant);
        assertThat(droppedAs.dropped())
                .extracting(NeedsTemplatePreviewResponse.Dropped::field,
                        NeedsTemplatePreviewResponse.Dropped::reason)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("asTier", "QUOTE_WORD_MISSING"));
        assertThat(field(droppedAs, "asTier").must()).isNull();
        assertThat(field(droppedAs, "asTier").want()).isEqualTo(2L);
        assertThat(field(droppedAs, "asTier").source()).isEqualTo("CATEGORY");
    }

    @Test
    void dropsChangesWhenQuoteHasNoQuoteWord() {
        record Case(String field, String value, String quote) {
        }
        List<Case> cases = List.of(
                new Case("ramUpgrade", "true", "추가하고 싶어요"),
                new Case("usbC", "true", "좋아요"),
                new Case("charger", "true", "같이 들고 다녀요"),
                new Case("license", "true", "있어요"),
                new Case("priority", "PORTABILITY", "중요해요"),
                new Case("os", "WINDOWS_PREINSTALLED", "좋아요"));
        for (Case item : cases) {
            NeedsTemplateDraft draft = new NeedsTemplateDraft(
                    null, List.of(), null,
                    List.of(new NeedsTemplateDraft.ChangeDraft(
                            item.field(), item.value(), "MUST", item.quote())),
                    List.of());
            NeedsTemplatePreviewResponse response = preview(item.quote(), draft);

            assertThat(response.downgraded()).as(item.field()).isEmpty();
            assertThat(response.dropped())
                    .as(item.field())
                    .extracting(NeedsTemplatePreviewResponse.Dropped::field,
                            NeedsTemplatePreviewResponse.Dropped::reason)
                    .containsExactly(org.assertj.core.groups.Tuple.tuple(item.field(), "QUOTE_WORD_MISSING"));
            assertThat(field(response, item.field()).must()).as(item.field()).isNull();
            assertThat(field(response, item.field()).want()).as(item.field()).isNull();
            assertThat(field(response, item.field()).source()).as(item.field()).isNull();
        }
    }

    @Test
    void keepsChangesWhenQuoteHasQuoteWord() {
        record Case(String field, String value, String quote, Object expected) {
        }
        List<Case> cases = List.of(
                new Case("cpuTier", "4", "CPU 좋아요", 4L),
                new Case("gpuTier", "3", "라데온 좋아요", 3L),
                new Case("asTier", "2", "A/S 좋아요", 2L),
                new Case("ramUpgrade", "true", "램 업그레이드", true),
                new Case("usbC", "true", "C타입 충전", true),
                new Case("charger", "true", "어댑터 있어요", true),
                new Case("license", "true", "제품키 있어요", true),
                new Case("priority", "PERFORMANCE", "성능이 중요해요", "PERFORMANCE"));
        for (Case item : cases) {
            NeedsTemplateDraft draft = new NeedsTemplateDraft(
                    null, List.of(), null,
                    List.of(new NeedsTemplateDraft.ChangeDraft(
                            item.field(), item.value(), "MUST", item.quote())),
                    List.of());
            NeedsTemplatePreviewResponse response = preview(item.quote(), draft);

            assertThat(response.dropped()).as(item.field()).isEmpty();
            assertThat(response.downgraded()).as(item.field()).isEmpty();
            assertThat(field(response, item.field()).must()).as(item.field()).isEqualTo(item.expected());
            assertThat(field(response, item.field()).want()).as(item.field()).isNull();
            assertThat(field(response, item.field()).source()).as(item.field()).isEqualTo("USER_MUST");
        }
    }

    @Test
    void keepsGpuTierMustWhenChipTableDeterminesTier() {
        String text = "Arc B370이면 좋아요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                null, List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("gpuTier", "4", "MUST", "Arc B370")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded()).isEmpty();
        assertThat(field(response, "gpuTier").must()).isEqualTo(2L);
        assertThat(field(response, "gpuTier").want()).isNull();
        assertThat(field(response, "gpuTier").source()).isEqualTo("USER_MUST");
    }

    @Test
    void dropsCategoryMustEchoWithoutNumberButKeepsCategoryWantAsUserValue() {
        String text = "대학생이고 램은 좋아요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("cpuTier", "2", "MUST", "대학생"),
                        new NeedsTemplateDraft.ChangeDraft("ram", "16", "MUST", "램은 좋아요")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded())
                .extracting(NeedsTemplatePreviewResponse.Downgraded::field)
                .containsExactly("ram");
        assertThat(number(field(response, "cpuTier").must())).isEqualTo(2.0);
        assertThat(field(response, "cpuTier").want()).isNull();
        assertThat(field(response, "cpuTier").source()).isEqualTo("CATEGORY");
        assertThat(field(response, "ram").must()).isNull();
        assertThat(number(field(response, "ram").want())).isEqualTo(16.0);
        assertThat(field(response, "ram").source()).isEqualTo("USER_WANT");
    }

    @Test
    void keepsCategoryMustWhenEchoedMustQuoteHasNumber() {
        String text = "대학생이고 램은 16GB예요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("ram", "16", "MUST", "램은 16GB예요")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded()).isEmpty();
        assertThat(number(field(response, "ram").must())).isEqualTo(16.0);
        assertThat(field(response, "ram").want()).isNull();
        assertThat(field(response, "ram").source()).isEqualTo("USER_MUST");
    }

    @Test
    void keepsOsAndCarryCategoryWhenEchoedMustMatchesEvenWithNumber() {
        String text = "윈도우 11이고 매일 24시간 써요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("os", "WINDOWS_PREINSTALLED", "MUST", "윈도우 11"),
                        new NeedsTemplateDraft.ChangeDraft("carry", "DAILY", "MUST", "매일 24시간")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded()).isEmpty();
        assertThat((List<String>) field(response, "os").must()).containsExactly("WINDOWS_PREINSTALLED");
        assertThat(field(response, "os").source()).isEqualTo("CATEGORY");
        assertThat(field(response, "carry").must()).isEqualTo("DAILY");
        assertThat(field(response, "carry").source()).isEqualTo("CATEGORY");
    }

    @Test
    void keepsOsUserMustWhenCombinedValuesDifferFromCategory() {
        String text = "윈도우 11이랑 맥도 써요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("os", "WINDOWS_PREINSTALLED", "MUST", "윈도우 11"),
                        new NeedsTemplateDraft.ChangeDraft("os", "MACOS", "MUST", "맥도 써요")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded()).isEmpty();
        assertThat((List<String>) field(response, "os").must())
                .containsExactly("WINDOWS_PREINSTALLED", "MACOS");
        assertThat(field(response, "os").source()).isEqualTo("USER_MUST");
    }

    @Test
    void storesBrandWantsInWantInsteadOfMust() {
        String text = "가능하면 삼성이나 LG, 델은 빼 주세요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft(
                                "brandInclude", "SAMSUNG", "WANT", "가능하면 삼성이나 LG"),
                        new NeedsTemplateDraft.ChangeDraft(
                                "brandInclude", "LG", "WANT", "가능하면 삼성이나 LG"),
                        new NeedsTemplateDraft.ChangeDraft(
                                "brandExclude", "DELL", "WANT", "델은 빼 주세요")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded()).isEmpty();
        assertThat(field(response, "brandInclude").must()).isNull();
        assertThat((List<String>) field(response, "brandInclude").want()).containsExactly("SAMSUNG", "LG");
        assertThat(field(response, "brandInclude").source()).isEqualTo("USER_WANT");
        assertThat(field(response, "brandExclude").must()).isNull();
        assertThat((List<String>) field(response, "brandExclude").want()).containsExactly("DELL");
        assertThat(field(response, "brandExclude").source()).isEqualTo("USER_WANT");
    }

    @Test
    void keepsBrandMustAndWantSeparate() {
        String text = "삼성은 꼭, 가능하면 LG도";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                null, List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("brandInclude", "SAMSUNG", "MUST", "삼성은 꼭"),
                        new NeedsTemplateDraft.ChangeDraft("brandInclude", "LG", "WANT", "가능하면 LG도")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded()).isEmpty();
        assertThat((List<String>) field(response, "brandInclude").must()).containsExactly("SAMSUNG");
        assertThat((List<String>) field(response, "brandInclude").want()).containsExactly("LG");
        assertThat(field(response, "brandInclude").source()).isEqualTo("USER_MUST");
    }

    @Test
    void keepsGpuTierMustWhenQuoteNamesGraphicsOrCard() {
        for (String quote : List.of("그래픽", "외장", "GPU", "RTX 4050")) {
            String text = "노트북 " + quote + " 좋아요";
            NeedsTemplateDraft draft = new NeedsTemplateDraft(
                    null, List.of(), null,
                    List.of(new NeedsTemplateDraft.ChangeDraft("gpuTier", "3", "MUST", quote)),
                    List.of());
            NeedsTemplatePreviewResponse response = preview(text, draft);

            assertThat(response.dropped()).as(quote).isEmpty();
            assertThat(response.downgraded()).as(quote).isEmpty();
            assertThat(number(field(response, "gpuTier").must())).as(quote).isEqualTo(3.0);
            assertThat(field(response, "gpuTier").want()).as(quote).isNull();
            assertThat(field(response, "gpuTier").source()).as(quote).isEqualTo("USER_MUST");
        }
    }

    @Test
    void comparesGramQuotesAgainstKilogramWeight() {
        for (String quote : List.of("무게는 980g이면 좋아요", "무게는 980 그램이면 좋아요")) {
            NeedsTemplateDraft draft = new NeedsTemplateDraft(
                    null, List.of(), null,
                    List.of(new NeedsTemplateDraft.ChangeDraft("weight", "0.98", "MUST", quote)),
                    List.of());
            NeedsTemplatePreviewResponse response = preview(quote, draft);

            assertThat(response.dropped()).as(quote).isEmpty();
            assertThat(response.downgraded()).as(quote).isEmpty();
            assertThat(number(field(response, "weight").must())).as(quote).isEqualTo(0.98);
            assertThat(field(response, "weight").want()).as(quote).isNull();
            assertThat(field(response, "weight").source()).as(quote).isEqualTo("USER_MUST");
        }
    }

    @Test
    void allowsOneCharacterQuoteForManufacturerFieldsOnly() {
        String text = "델은 빼 주세요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                null, List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("brandExclude", "DELL", "MUST", "델")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded()).isEmpty();
        assertThat((List<String>) field(response, "brandExclude").must()).containsExactly("DELL");
        assertThat(field(response, "brandExclude").source()).isEqualTo("USER_MUST");

        NeedsTemplateDraft shortQuote = new NeedsTemplateDraft(
                null, List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("priority", "PERFORMANCE", "MUST", "성")),
                List.of());
        NeedsTemplatePreviewResponse rejected = preview("성능이 중요해요", shortQuote);
        assertThat(rejected.dropped())
                .extracting(NeedsTemplatePreviewResponse.Dropped::field,
                        NeedsTemplatePreviewResponse.Dropped::reason)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("priority", "QUOTE_TOO_SHORT"));
    }

    @Test
    void categoryWantEqualMustAndWantBothRemainAsUserValues() {
        String text = "대학생이고 램은 16GB예요";
        for (String level : List.of("MUST", "WANT")) {
            NeedsTemplateValidator.Validation validation = NeedsTemplateValidator.validate(
                    text,
                    new NeedsTemplateDraft("STUDENT", List.of(), null,
                            List.of(new NeedsTemplateDraft.ChangeDraft("ram", "16", level, "램은 16GB예요")),
                            List.of()),
                    CATALOG);
            assertThat(validation.changes()).as(level).anySatisfy(change -> {
                assertThat(change.field()).isEqualTo("ram");
                assertThat(change.level()).isEqualTo(level);
                assertThat(change.value()).isEqualTo(16L);
            });
            assertThat(validation.result().fields().get("ram").source()).as(level)
                    .isEqualTo("MUST".equals(level) ? "USER_MUST" : "USER_WANT");
        }
    }

    @Test
    void categoryMustEchoWithoutNumberDoesNotRemainButOtherMustValuesDo() {
        String text = "대학생이고 문서용이고 램은 좋아요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("cpuTier", "2", "MUST", "대학생"),
                        new NeedsTemplateDraft.ChangeDraft("ram", "16", "MUST", "램은 좋아요")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(field(response, "cpuTier").source()).isEqualTo("CATEGORY");
        assertThat(response.raw().changes()).hasSize(2);
        assertThat(field(response, "ram").must()).isNull();
        assertThat(number(field(response, "ram").want())).isEqualTo(16.0);
        assertThat(field(response, "ram").source()).isEqualTo("USER_WANT");
    }

    @Test
    void quoteNumberUsesSentenceOnlyWhenNumberHasUnit() {
        String withUnit = "코딩용 32GB";
        NeedsTemplateDraft withUnitDraft = new NeedsTemplateDraft(
                "DEVELOPER", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("ram", "32", "MUST", "코딩용")),
                List.of());
        NeedsTemplatePreviewResponse kept = preview(withUnit, withUnitDraft);
        assertThat(kept.dropped()).isEmpty();
        assertThat(kept.downgraded()).isEmpty();
        assertThat(number(field(kept, "ram").must())).isEqualTo(32.0);
        assertThat(field(kept, "ram").source()).isEqualTo("USER_MUST");

        String unitless = "코딩용 32";
        NeedsTemplateDraft unitlessDraft = new NeedsTemplateDraft(
                "DEVELOPER", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("ram", "32", "MUST", "코딩용")),
                List.of());
        NeedsTemplatePreviewResponse dropped = preview(unitless, unitlessDraft);
        assertThat(dropped.downgraded()).isEmpty();
        assertThat(dropped.dropped())
                .extracting(NeedsTemplatePreviewResponse.Dropped::field,
                        NeedsTemplatePreviewResponse.Dropped::reason)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("ram", "QUOTE_WORD_MISSING"));
        assertThat(number(field(dropped, "ram").must())).isEqualTo(16.0);
        assertThat(number(field(dropped, "ram").want())).isEqualTo(32.0);
        assertThat(field(dropped, "ram").source()).isEqualTo("CATEGORY");
    }

    @Test
    void quoteNumberUsesSentenceNumberWithExtendedKoreanUnits() {
        for (String sentence : List.of("코딩용 램 32기가", "코딩용 램 32기가바이트")) {
            NeedsTemplateDraft draft = new NeedsTemplateDraft(
                    "DEVELOPER", List.of(), null,
                    List.of(new NeedsTemplateDraft.ChangeDraft("ram", "32", "MUST", "코딩용")),
                    List.of());
            NeedsTemplatePreviewResponse response = preview(sentence, draft);

            assertThat(response.dropped()).as(sentence).isEmpty();
            assertThat(response.downgraded()).as(sentence).isEmpty();
            assertThat(number(field(response, "ram").must())).as(sentence).isEqualTo(32.0);
            assertThat(field(response, "ram").source()).as(sentence).isEqualTo("USER_MUST");
        }
        for (String sentence : List.of("가볍게 1.3키로", "가볍게 1.3킬로", "가볍게 1.3킬로그램")) {
            NeedsTemplateDraft draft = new NeedsTemplateDraft(
                    null, List.of(), null,
                    List.of(new NeedsTemplateDraft.ChangeDraft("weight", "1.3", "MUST", "가볍게")),
                    List.of());
            NeedsTemplatePreviewResponse response = preview(sentence, draft);

            assertThat(response.dropped()).as(sentence).isEmpty();
            assertThat(response.downgraded()).as(sentence).isEmpty();
            assertThat(number(field(response, "weight").must())).as(sentence).isEqualTo(1.3);
            assertThat(field(response, "weight").source()).as(sentence).isEqualTo("USER_MUST");
        }
    }

    @Test
    void keepsStricterGuessAsCategoryWantAndDropsUnjustifiedGuesses() {
        String sentence = "강의실에 콘센트가 거의 없어요";
        for (String level : List.of("MUST", "WANT")) {
            NeedsTemplateValidator.Validation validation = NeedsTemplateValidator.validate(
                    sentence,
                    new NeedsTemplateDraft("STUDENT", List.of(), null,
                            List.of(new NeedsTemplateDraft.ChangeDraft(
                                    "battery", "75", level, sentence)),
                            List.of()),
                    CATALOG);
            assertThat(validation.dropped()).as(level).isEmpty();
            assertThat(validation.changes()).as(level).anySatisfy(change -> {
                assertThat(change.field()).isEqualTo("battery");
                assertThat(change.level()).isEqualTo("GUESS");
                assertThat(change.value()).isEqualTo(75L);
            });
            NeedsTemplateResult.FieldValue battery = validation.result().fields().get("battery");
            assertThat(battery.must()).as(level).isNull();
            assertThat(battery.want()).as(level).isEqualTo(75L);
            assertThat(battery.source()).as(level).isEqualTo("CATEGORY");
            assertThat(validation.downgraded()).as(level)
                    .extracting(NeedsTemplatePreviewResponse.Downgraded::field)
                    .containsExactlyElementsOf("MUST".equals(level) ? List.of("battery") : List.of());
        }

        NeedsTemplatePreviewResponse equal = preview(sentence, new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("battery", "55", "MUST", sentence)),
                List.of()));
        assertThat(equal.dropped())
                .extracting(NeedsTemplatePreviewResponse.Dropped::field)
                .containsExactly("battery");
        assertThat(number(field(equal, "battery").want())).isEqualTo(55.0);
        assertThat(field(equal, "battery").source()).isEqualTo("CATEGORY");

        NeedsTemplatePreviewResponse betweenMustAndWant = preview("출퇴근이 힘들어요", new NeedsTemplateDraft(
                "COMMUTER", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("weight", "1.3", "MUST", "출퇴근이 힘들어요")),
                List.of()));
        assertThat(betweenMustAndWant.dropped())
                .extracting(NeedsTemplatePreviewResponse.Dropped::field)
                .containsExactly("weight");
        assertThat(number(field(betweenMustAndWant, "weight").must())).isEqualTo(1.4);
        assertThat(number(field(betweenMustAndWant, "weight").want())).isEqualTo(1.2);

        NeedsTemplatePreviewResponse stricterWeight = preview("출퇴근이 힘들어요", new NeedsTemplateDraft(
                "COMMUTER", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("weight", "1.1", "MUST", "출퇴근이 힘들어요")),
                List.of()));
        assertThat(stricterWeight.dropped()).isEmpty();
        assertThat(number(field(stricterWeight, "weight").must())).isEqualTo(1.4);
        assertThat(number(field(stricterWeight, "weight").want())).isEqualTo(1.1);
        assertThat(field(stricterWeight, "weight").source()).isEqualTo("CATEGORY");

        NeedsTemplatePreviewResponse noCategoryBaseline = preview("출퇴근이 힘들어요", new NeedsTemplateDraft(
                "OFFICE", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("battery", "65", "WANT", "출퇴근이 힘들어요")),
                List.of()));
        assertThat(noCategoryBaseline.dropped()).isEmpty();
        assertThat(field(noCategoryBaseline, "battery").must()).isNull();
        assertThat(number(field(noCategoryBaseline, "battery").want())).isEqualTo(65.0);
        assertThat(field(noCategoryBaseline, "battery").source()).isEqualTo("CATEGORY");
    }

    @Test
    void asTierOneRequiresDomesticOrMajorBrandEvidence() {
        for (String quote : List.of("국내 AS", "대기업 AS", "삼성 AS", "엘지 AS", "LG AS")) {
            NeedsTemplatePreviewResponse response = preview(quote, new NeedsTemplateDraft(
                    null, List.of(), null,
                    List.of(new NeedsTemplateDraft.ChangeDraft("asTier", "1", "MUST", quote)),
                    List.of()));
            assertThat(response.dropped()).as(quote).isEmpty();
            assertThat(field(response, "asTier").must()).as(quote).isEqualTo(1L);
            assertThat(field(response, "asTier").source()).as(quote).isEqualTo("USER_MUST");
        }
        for (String quote : List.of("AS 좋아요", "수리 잘돼요")) {
            NeedsTemplatePreviewResponse response = preview(quote, new NeedsTemplateDraft(
                    null, List.of(), null,
                    List.of(new NeedsTemplateDraft.ChangeDraft("asTier", "1", "MUST", quote)),
                    List.of()));
            assertThat(response.dropped()).as(quote).isEmpty();
            assertThat(field(response, "asTier").must()).as(quote).isEqualTo(2L);
            assertThat(field(response, "asTier").source()).as(quote).isEqualTo("USER_MUST");
        }
    }

    @Test
    void dropsScreenBoundOppositeToQuoteDirection() {
        String lowerSentence = "화면 15인치 이상";
        NeedsTemplateDraft lowerDraft = new NeedsTemplateDraft(
                null, List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("screenMin", "15", "MUST", "15인치 이상"),
                        new NeedsTemplateDraft.ChangeDraft("screenMax", "15", "MUST", "15인치 이상")),
                List.of());
        NeedsTemplatePreviewResponse lower = preview(lowerSentence, lowerDraft);
        assertThat(lower.dropped())
                .extracting(NeedsTemplatePreviewResponse.Dropped::field,
                        NeedsTemplatePreviewResponse.Dropped::reason)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("screenMax", "DIRECTION_MISMATCH"));
        assertThat(number(field(lower, "screenMin").must())).isEqualTo(15.0);
        assertThat(field(lower, "screenMax").must()).isNull();
        assertThat(field(lower, "screenMax").want()).isNull();

        String upperSentence = "화면은 15인치 이하예요";
        NeedsTemplateDraft upperDraft = new NeedsTemplateDraft(
                null, List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("screenMin", "15", "MUST", "15인치 이하"),
                        new NeedsTemplateDraft.ChangeDraft("screenMax", "15", "MUST", "15인치 이하")),
                List.of());
        NeedsTemplatePreviewResponse upper = preview(upperSentence, upperDraft);
        assertThat(upper.dropped())
                .extracting(NeedsTemplatePreviewResponse.Dropped::field,
                        NeedsTemplatePreviewResponse.Dropped::reason)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("screenMin", "DIRECTION_MISMATCH"));
        assertThat(field(upper, "screenMin").must()).isNull();
        assertThat(number(field(upper, "screenMax").must())).isEqualTo(15.0);

        String rangeSentence = "13인치 이상 15인치 이하";
        NeedsTemplateDraft rangeDraft = new NeedsTemplateDraft(
                null, List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("screenMin", "13", "MUST", rangeSentence),
                        new NeedsTemplateDraft.ChangeDraft("screenMax", "15", "MUST", rangeSentence)),
                List.of());
        NeedsTemplatePreviewResponse range = preview(rangeSentence, rangeDraft);
        assertThat(range.dropped()).isEmpty();
        assertThat(number(field(range, "screenMin").must())).isEqualTo(13.0);
        assertThat(number(field(range, "screenMax").must())).isEqualTo(15.0);
    }

    @Test
    void screenRangeWordsKeepBothBounds() {
        record Case(String text, String minValue, String maxValue, long expectedMin, long expectedMax) {
        }
        List<Case> cases = List.of(
                new Case("15인치에서 16인치 사이", "15", "16", 15L, 16L),
                new Case("13.4~14.5인치 사이로", "13.4", "14.5", 13L, 14L));
        for (Case item : cases) {
            NeedsTemplateDraft draft = new NeedsTemplateDraft(
                    null, List.of(), null,
                    List.of(
                            new NeedsTemplateDraft.ChangeDraft("screenMin", item.minValue(), "MUST", item.text()),
                            new NeedsTemplateDraft.ChangeDraft("screenMax", item.maxValue(), "MUST", item.text())),
                    List.of());
            NeedsTemplatePreviewResponse response = preview(item.text(), draft);

            assertThat(response.dropped()).as(item.text()).isEmpty();
            assertThat(response.downgraded()).as(item.text()).isEmpty();
            assertThat(field(response, "screenMin").must()).as(item.text()).isEqualTo(item.expectedMin());
            assertThat(field(response, "screenMax").must()).as(item.text()).isEqualTo(item.expectedMax());
            assertThat(field(response, "screenMin").source()).as(item.text()).isEqualTo("USER_MUST");
            assertThat(field(response, "screenMax").source()).as(item.text()).isEqualTo("USER_MUST");
        }
    }

    @Test
    void quoteNumbersWithoutUnitsAndQuoteNumberUnitsCountAsEvidence() {
        NeedsTemplatePreviewResponse both = preview("16/512 모델이면 돼요", new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("ram", "16", "MUST", "16/512 모델이면 돼요"),
                        new NeedsTemplateDraft.ChangeDraft("storage", "512", "MUST", "16/512 모델이면 돼요")),
                List.of()));
        assertThat(both.dropped()).isEmpty();
        assertThat(both.downgraded()).isEmpty();
        assertThat(number(field(both, "ram").must())).isEqualTo(16.0);
        assertThat(field(both, "ram").source()).isEqualTo("USER_MUST");
        assertThat(number(field(both, "storage").must())).isEqualTo(512.0);
        assertThat(field(both, "storage").source()).isEqualTo("USER_MUST");

        NeedsTemplatePreviewResponse quoteUnit = preview("32GB면 충분해요", new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("ram", "32", "MUST", "32GB면 충분해요")),
                List.of()));
        assertThat(quoteUnit.dropped()).isEmpty();
        assertThat(quoteUnit.downgraded()).isEmpty();
        assertThat(number(field(quoteUnit, "ram").must())).isEqualTo(32.0);
        assertThat(field(quoteUnit, "ram").source()).isEqualTo("USER_MUST");
    }

    @Test
    void sentenceNumberWithUnitMustMatchTheFieldValue() {
        String text = "직장인인데 SSD 1TB요";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "OFFICE", List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("storage", "1024", "MUST", "SSD 1TB요"),
                        new NeedsTemplateDraft.ChangeDraft("ram", "16", "MUST", "직장인인데")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(number(field(response, "storage").must())).isEqualTo(1024.0);
        assertThat(field(response, "storage").source()).isEqualTo("USER_MUST");
        assertThat(response.dropped())
                .extracting(NeedsTemplatePreviewResponse.Dropped::field)
                .containsExactly("ram");
        assertThat(field(response, "ram").must()).isNull();
        assertThat(number(field(response, "ram").want())).isEqualTo(16.0);
        assertThat(field(response, "ram").source()).isEqualTo("CATEGORY");
    }

    @Test
    void gpuTierSentenceChipGradeMustMatchAiValue() {
        String text = "배그용 rtx5060급 이상에 144hz 이상 필수임";
        NeedsTemplateDraft draft = new NeedsTemplateDraft(
                "HEAVY_GAME", List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("gpuTier", "4", "MUST", "배그용"),
                        new NeedsTemplateDraft.ChangeDraft("refreshRate", "144", "MUST", "144hz 이상")),
                List.of());
        NeedsTemplatePreviewResponse response = preview(text, draft);

        assertThat(response.dropped()).isEmpty();
        assertThat(response.downgraded()).isEmpty();
        assertThat(field(response, "gpuTier").must()).isEqualTo(4L);
        assertThat(field(response, "gpuTier").source()).isEqualTo("USER_MUST");
        assertThat(number(field(response, "refreshRate").must())).isEqualTo(144.0);
        assertThat(field(response, "refreshRate").source()).isEqualTo("USER_MUST");

        NeedsTemplatePreviewResponse wrongTier = preview(text, new NeedsTemplateDraft(
                "HEAVY_GAME", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("gpuTier", "2", "MUST", "배그용")),
                List.of()));
        assertThat(wrongTier.dropped())
                .extracting(NeedsTemplatePreviewResponse.Dropped::field)
                .containsExactly("gpuTier");
    }

    @Test
    void addedQuoteWordsKeepConditions() {
        NeedsTemplatePreviewResponse installed = preview("윈도우는 직접 설치할 수 있어요", new NeedsTemplateDraft(
                null, List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft(
                        "os", "WINDOWS_SELF_INSTALL", "MUST", "직접 설치할 수 있어요")),
                List.of()));
        assertThat(installed.dropped()).isEmpty();
        assertThat((List<String>) field(installed, "os").must())
                .containsExactlyInAnyOrder("WINDOWS_SELF_INSTALL", "WINDOWS_PREINSTALLED");

        NeedsTemplatePreviewResponse installedShort = preview("윈도우는 직접 깔 수 있어요", new NeedsTemplateDraft(
                null, List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft(
                        "os", "WINDOWS_SELF_INSTALL", "MUST", "직접 깔 수 있어요")),
                List.of()));
        assertThat(installedShort.dropped()).isEmpty();
        assertThat((List<String>) field(installedShort, "os").must())
                .containsExactlyInAnyOrder("WINDOWS_SELF_INSTALL", "WINDOWS_PREINSTALLED");

        NeedsTemplatePreviewResponse tera = preview("저장 공간은 적어도 한 테라요", new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("storage", "1024", "WANT", "적어도 한 테라요")),
                List.of()));
        assertThat(tera.dropped()).isEmpty();
        assertThat(number(field(tera, "storage").want())).isEqualTo(1024.0);
        assertThat(field(tera, "storage").source()).isEqualTo("USER_WANT");

        NeedsTemplatePreviewResponse tb = preview("용량은 tb면 충분해요", new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("storage", "1024", "WANT", "tb면 충분해요")),
                List.of()));
        assertThat(tb.dropped()).isEmpty();
        assertThat(number(field(tb, "storage").want())).isEqualTo(1024.0);
        assertThat(field(tb, "storage").source()).isEqualTo("USER_WANT");

        for (String quote : List.of("무거운 건 싫어요", "묵직한 건 싫어요")) {
            NeedsTemplatePreviewResponse weight = preview(quote, new NeedsTemplateDraft(
                    null, List.of(), null,
                    List.of(new NeedsTemplateDraft.ChangeDraft("weight", "1.2", "WANT", quote)),
                    List.of()));
            assertThat(weight.dropped()).as(quote).isEmpty();
            assertThat(number(field(weight, "weight").want())).as(quote).isEqualTo(1.2);
            assertThat(field(weight, "weight").source()).as(quote).isEqualTo("USER_WANT");
        }
    }

    @Test
    void baselineLessGuessesStayAsGuess() {
        String brightnessQuote = "창가 자리에서 일하는 날이 많아요";
        NeedsTemplatePreviewResponse brightness = preview(brightnessQuote, new NeedsTemplateDraft(
                "DEVELOPER", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("brightness", "400", "MUST", brightnessQuote)),
                List.of()));
        assertThat(brightness.dropped()).isEmpty();
        assertThat(brightness.downgraded())
                .extracting(NeedsTemplatePreviewResponse.Downgraded::field)
                .containsExactly("brightness");
        assertThat(field(brightness, "brightness").must()).isNull();
        assertThat(number(field(brightness, "brightness").want())).isEqualTo(400.0);
        assertThat(field(brightness, "brightness").source()).isEqualTo("CATEGORY");

        String screenQuote = "작은 글씨는 잘 못 보세요";
        NeedsTemplatePreviewResponse screen = preview(screenQuote, new NeedsTemplateDraft(
                "STUDENT", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("screenMin", "16", "MUST", screenQuote)),
                List.of()));
        assertThat(screen.dropped()).isEmpty();
        assertThat(field(screen, "screenMin").must()).isNull();
        assertThat(number(field(screen, "screenMin").want())).isEqualTo(16.0);
        assertThat(field(screen, "screenMin").source()).isEqualTo("CATEGORY");

        String storageQuote = "게임을 여러 개 깔아 두는 편";
        NeedsTemplatePreviewResponse storage = preview(storageQuote, new NeedsTemplateDraft(
                "LIGHT_GAME", List.of(), null,
                List.of(new NeedsTemplateDraft.ChangeDraft("storage", "1024", "MUST", storageQuote)),
                List.of()));
        assertThat(storage.dropped()).isEmpty();
        assertThat(field(storage, "storage").must()).isNull();
        assertThat(number(field(storage, "storage").want())).isEqualTo(1024.0);
        assertThat(field(storage, "storage").source()).isEqualTo("CATEGORY");
    }

    @Test
    void dropsAllGuessesWhenSameQuoteSupportsThreeOrMoreFields() {
        String officeQuote = "직장인인데";
        NeedsTemplateDraft officeDraft = new NeedsTemplateDraft(
                "OFFICE", List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("os", "WINDOWS_PREINSTALLED", "MUST", officeQuote),
                        new NeedsTemplateDraft.ChangeDraft("cpuTier", "3", "MUST", officeQuote),
                        new NeedsTemplateDraft.ChangeDraft("ram", "16", "MUST", officeQuote),
                        new NeedsTemplateDraft.ChangeDraft("storage", "512", "MUST", officeQuote),
                        new NeedsTemplateDraft.ChangeDraft("battery", "65", "MUST", officeQuote),
                        new NeedsTemplateDraft.ChangeDraft("screenMin", "15", "MUST", officeQuote)),
                List.of());
        NeedsTemplatePreviewResponse office = preview(officeQuote, officeDraft);
        assertThat(office.dropped())
                .extracting(NeedsTemplatePreviewResponse.Dropped::field)
                .containsExactly("os", "cpuTier", "ram", "storage", "battery", "screenMin");
        assertThat(office.template().fields().get("battery").want()).isNull();
        assertThat(office.template().fields().get("cpuTier").must()).isEqualTo(2L);
        assertThat(office.template().fields().get("ram").source()).isEqualTo("CATEGORY");
        assertThat(office.template().fields().get("ram").want()).isEqualTo(16L);

        String minecraftQuote = "마크에서 건축만 해요";
        NeedsTemplateDraft minecraftDraft = new NeedsTemplateDraft(
                "LIGHT_GAME", List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("cpuTier", "3", "MUST", minecraftQuote),
                        new NeedsTemplateDraft.ChangeDraft("gpuTier", "2", "MUST", minecraftQuote),
                        new NeedsTemplateDraft.ChangeDraft("ram", "16", "MUST", minecraftQuote),
                        new NeedsTemplateDraft.ChangeDraft("storage", "512", "MUST", minecraftQuote),
                        new NeedsTemplateDraft.ChangeDraft("battery", "60", "MUST", minecraftQuote)),
                List.of());
        NeedsTemplatePreviewResponse minecraft = preview(minecraftQuote, minecraftDraft);
        assertThat(minecraft.dropped())
                .extracting(NeedsTemplatePreviewResponse.Dropped::field)
                .containsExactly("cpuTier", "gpuTier", "ram", "storage", "battery");
        assertThat(minecraft.template().fields().get("battery").want()).isNull();

        String twoQuote = "창가 자리에서 일하는 날이 많아요";
        NeedsTemplatePreviewResponse two = preview(twoQuote, new NeedsTemplateDraft(
                "DEVELOPER", List.of(), null,
                List.of(
                        new NeedsTemplateDraft.ChangeDraft("brightness", "400", "MUST", twoQuote),
                        new NeedsTemplateDraft.ChangeDraft("screenMin", "16", "MUST", twoQuote)),
                List.of()));
        assertThat(two.dropped()).isEmpty();
        assertThat(number(field(two, "brightness").want())).isEqualTo(400.0);
        assertThat(number(field(two, "screenMin").want())).isEqualTo(16.0);
    }

    @Test
    void dropsWantWhenItIsNotStricterThanMustForSameField() {
        record Case(String text, String mustValue, String mustQuote, String wantValue, String wantQuote) {
        }
        List<Case> cases = List.of(
                new Case("램은 16GB 꼭, 16GB면 더 좋고", "16", "16GB 꼭", "16", "16GB면 더 좋고"),
                new Case("램은 32GB 꼭, 16GB면 더 좋고", "32", "32GB 꼭", "16", "16GB면 더 좋고"));
        for (Case item : cases) {
            NeedsTemplateValidator.Validation validation = NeedsTemplateValidator.validate(
                    item.text(),
                    new NeedsTemplateDraft(null, List.of(), null,
                            List.of(new NeedsTemplateDraft.ChangeDraft("ram", item.mustValue(), "MUST", item.mustQuote()),
                                    new NeedsTemplateDraft.ChangeDraft("ram", item.wantValue(), "WANT", item.wantQuote())),
                            List.of()),
                    CATALOG);
            assertThat(validation.changes()).filteredOn(change -> "ram".equals(change.field()))
                    .extracting(NeedsTemplateMerger.Change::level)
                    .containsExactly("MUST");
            assertThat(validation.result().fields().get("ram").must()).isNotNull();
            assertThat(validation.result().fields().get("ram").want()).isNull();
        }
        NeedsTemplateResult merged = NeedsTemplateMerger.merge(
                CATALOG, null, List.of(),
                List.of(new NeedsTemplateMerger.Change("ram", "MUST", 16L),
                        new NeedsTemplateMerger.Change("ram", "WANT", 16L)));
        assertThat(merged.fields().get("ram").must()).isEqualTo(16L);
        assertThat(merged.fields().get("ram").want()).isNull();
    }

    private static NeedsTemplatePreviewResponse preview(String text, NeedsTemplateDraft draft) {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                AiTestSupport.chatResponse(MAPPER.writeValueAsString(draft)))) {
            NeedsTemplatePreviewService service = new NeedsTemplatePreviewService(fixture.client, CATALOG);
            return service.preview(text);
        }
    }

    private static NeedsTemplateResult.FieldValue field(NeedsTemplatePreviewResponse response, String key) {
        return response.template().fields().get(key);
    }

    private static double number(Object value) {
        return ((Number) value).doubleValue();
    }
}
