package going9.laptopgg.ai;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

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
