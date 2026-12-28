package going9.laptopgg.ai;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NeedsTemplateCatalogTest {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    @Test
    void loadsResourceAndExposesEveryFieldAndCategory() {
        NeedsTemplateCatalog catalog = new NeedsTemplateCatalog();
        assertThat(catalog.fields()).hasSize(22);
        assertThat(catalog.categories()).hasSize(11);
        assertThat(catalog.fields()).extracting(NeedsTemplateCatalog.Field::key)
                .contains("ram", "weight", "carry", "os");
        assertThat(catalog.categories()).extracting(NeedsTemplateCatalog.Category::id)
                .contains("STUDENT", "DEVELOPER", "MACBOOK");
        assertThat(catalog.field("priority").guide())
                .startsWith("제일 중요하다고 분명히 말했을 때만 넣는다. ");
        assertThat(catalog.field("ramUpgrade").guide())
                .isEqualTo("나중에 RAM을 추가하거나 교체하고 싶다고 말했을 때만 true");
        assertThat(catalog.category("LIGHT_GAME").when())
                .contains("마인크래프트(마크)처럼");
    }

    @Test
    void categoryRamAndVideoGpuValuesFollowReviewAdjustments() {
        NeedsTemplateCatalog catalog = new NeedsTemplateCatalog();
        for (String id : List.of("STUDENT", "OFFICE", "COMMUTER", "PARENTS", "LIGHT_GAME")) {
            NeedsTemplateCatalog.Category category = catalog.category(id);
            assertThat(category.must()).as(id).doesNotContainKey("ram");
            assertThat(category.want()).as(id).containsEntry("ram", 16L);
        }
        NeedsTemplateCatalog.Category video = catalog.category("VIDEO");
        assertThat(video.must()).doesNotContainKey("gpuTier")
                .containsEntry("cpuTier", 3L).containsEntry("ram", 16L);
        assertThat(video.want()).containsEntry("gpuTier", 3L);
    }

    @Test
    void loadsQuoteWordsWithoutSendingThemToAi() {
        NeedsTemplateCatalog catalog = new NeedsTemplateCatalog();
        Map<String, List<String>> expected = Map.ofEntries(
                Map.entry("cpuTier", List.of("cpu", "씨피유", "프로세서", "성능", "빠른", "빨라", "빠르", "고사양", "최상")),
                Map.entry("gpuTier", List.of("그래픽", "외장", "gpu", "rtx", "gtx", "지포스", "라데온")),
                Map.entry("ramUpgrade", List.of("램", "메모리", "ram", "증설", "업그레이드")),
                Map.entry("usbC", List.of("충전", "c타입", "씨타입", "usb", "pd", "보조배터리")),
                Map.entry("charger", List.of("충전기", "어댑터", "아답터")),
                Map.entry("license", List.of("라이선스", "라이센스", "정품", "제품키", "시디키", "키있")),
                Map.entry("asTier", List.of("as", "a/s", "서비스", "수리", "고장", "대기업")),
                Map.entry("priority", List.of("성능", "빠른", "빠르", "빨라", "사양", "가벼", "가볍", "휴대", "무게", "이동")),
                Map.entry("os", List.of("윈도", "맥", "os", "운영체제", "프리도스", "리눅스", "설치", "깔")),
                Map.entry("ram", List.of("램", "메모리", "ram")),
                Map.entry("storage", List.of("저장", "ssd", "용량", "하드", "테라", "tb")),
                Map.entry("screenMin", List.of("화면", "인치", "형")),
                Map.entry("screenMax", List.of("화면", "인치", "형")),
                Map.entry("resolution", List.of("해상도", "qhd", "uhd", "fhd", "4k", "3k", "2k")),
                Map.entry("brightness", List.of("밝기", "밝은", "니트", "nit")),
                Map.entry("refreshRate", List.of("주사율", "hz", "헤르츠", "부드러")),
                Map.entry("color", List.of("색", "srgb", "p3")),
                Map.entry("weight", List.of("무게", "kg", "키로", "킬로", "그램", "가벼", "가볍", "무거", "묵직")),
                Map.entry("battery", List.of("배터리", "wh")));
        for (Map.Entry<String, List<String>> entry : expected.entrySet()) {
            assertThat(catalog.field(entry.getKey()).quoteWords())
                    .as(entry.getKey())
                    .containsExactlyElementsOf(entry.getValue());
        }
        assertThat(catalog.field("carry").quoteWords()).isEmpty();
        assertThat(catalog.promptSuffixJson())
                .doesNotContain("quoteWords")
                .doesNotContain("씨피유")
                .doesNotContain("\"label\"")
                .doesNotContain("\"options\"");
        assertThat(catalog.schemaJson()).doesNotContain("quoteWords");
    }

    @Test
    void developerCategoryUsesRelaxedMustCpuAndWantsHigherCpu() {
        NeedsTemplateCatalog.Category developer = new NeedsTemplateCatalog().category("DEVELOPER");
        assertThat(developer.must()).containsEntry("cpuTier", 2L).containsEntry("ram", 16L);
        assertThat(developer.want()).containsEntry("cpuTier", 3L).containsEntry("ram", 32L)
                .containsEntry("storage", 1024L).containsEntry("asTier", 2L);
    }

    @Test
    void failsAtStartupWhenTemplateFieldHasNoCondition() throws Exception {
        JsonNode root = resourceTree();
        var extra = MAPPER.createObjectNode();
        extra.put("key", "mysteryCondition");
        extra.put("type", "MIN");
        extra.put("min", 1);
        extra.put("max", 2);
        extra.put("meaning", "테스트");
        extra.put("guide", "테스트");
        ((tools.jackson.databind.node.ArrayNode) root.get("fields")).add(extra);
        assertThatThrownBy(() -> NeedsTemplateCatalog.fromJson(root))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Condition");
    }

    @Test
    void failsWhenCategoryContainsUnknownField() throws Exception {
        JsonNode root = resourceTree();
        var first = root.get("categories").get(0);
        ((tools.jackson.databind.node.ObjectNode) first.get("must")).put("notAField", 1);
        assertThatThrownBy(() -> NeedsTemplateCatalog.fromJson(root))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown field");
    }

    @Test
    void failsWhenCategoryContainsUnknownTopLevelField() throws Exception {
        JsonNode root = resourceTree();
        var first = root.get("categories").get(0);
        ((tools.jackson.databind.node.ObjectNode) first).put("mysteryField", 1);
        assertThatThrownBy(() -> NeedsTemplateCatalog.fromJson(root))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown field");
    }

    @Test
    void failsWhenCategoryValueIsOutOfRange() throws Exception {
        JsonNode root = resourceTree();
        var first = root.get("categories").get(0);
        ((tools.jackson.databind.node.ObjectNode) first.get("must")).put("ram", 9999);
        assertThatThrownBy(() -> NeedsTemplateCatalog.fromJson(root))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("out of range");
    }

    @Test
    void failsWhenOptionValueIsOutsideFieldRange() throws Exception {
        JsonNode root = resourceTree();
        var weight = root.get("fields").get(15);
        ((tools.jackson.databind.node.ObjectNode) weight.get("options").get(0)).put("value", "99");
        assertThatThrownBy(() -> NeedsTemplateCatalog.fromJson(root))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("invalid");
    }

    private static JsonNode resourceTree() throws Exception {
        try (InputStream stream = NeedsTemplateCatalogTest.class.getResourceAsStream(
                "/going9/laptopgg/ai/needs-template.json")) {
            assertThat(stream).isNotNull();
            return MAPPER.readTree(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        }
    }
}
