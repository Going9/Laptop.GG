package going9.laptopgg.advice;

import going9.laptopgg.ai.NeedsTemplateCatalog;
import going9.laptopgg.ai.NeedsTemplateMerger;
import going9.laptopgg.web.view.ConditionUrls;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class NeedsQueryServiceTest {
    private final NeedsTemplateCatalog catalog = new NeedsTemplateCatalog();
    private final NeedsQueryService service = new NeedsQueryService(catalog);

    @Test
    void serializesCanonicalExampleAndOmitsCategorySameValues() {
        RecommendationNeeds needs = new RecommendationNeeds(
                "COMMUTER", List.of("LIGHT_GAME"), 1_500_000,
                List.of(
                        new NeedsTemplateMerger.Change("weight", "MUST", 1.3),
                        new NeedsTemplateMerger.Change("asTier", "MUST", 2L),
                        new NeedsTemplateMerger.Change("ram", "WANT", 32L)));
        Map<String, List<String>> params = service.toQueryParams(needs);
        assertThat(ConditionUrls.withConditions("/recommends/result", params)).isEqualTo(
                "/recommends/result?category=COMMUTER&also=LIGHT_GAME&budget=1500000"
                        + "&set=weight:MUST:1.3&set=asTier:MUST:2&set=ram:WANT:32");

        RecommendationNeeds sameAsCategory = new RecommendationNeeds(
                "OFFICE", List.of(), 1_500_000,
                List.of(new NeedsTemplateMerger.Change("ram", "MUST", 16L),
                        new NeedsTemplateMerger.Change("carry", "MUST", "SOMETIMES")));
        assertThat(service.toQueryParams(sameAsCategory).get("set"))
                .containsExactly("ram:MUST:16", "carry:MUST:SOMETIMES");
    }

    @Test
    void legacyCodingAndMinRamKeepsUserWantEvenWhenCategoryAlsoWants32() {
        NeedsParseResult legacy = service.parse(Map.of(
                "budget", List.of("2000000"),
                "purpose", List.of("CODING"),
                "minRam", List.of("32")), true);
        assertThat(legacy.valid()).isTrue();
        String url = ConditionUrls.withConditions("/recommends/result", service.toQueryParams(legacy.needs()));
        assertThat(url).contains("category=DEVELOPER", "budget=2000000", "set=ram:WANT:32")
                .doesNotContain("carry", "os=", "minRam=");
    }

    @Test
    void formKeepsExistingSameAsCategoryFieldExplicitSet() {
        var params = new org.springframework.util.LinkedMultiValueMap<String, String>();
        params.add("baseCategory", "DEVELOPER");
        params.add("category", "DEVELOPER");
        params.add("budget", "200");
        params.add("existingSet", "ram:WANT:32");
        params.add("must_carry", "SOMETIMES");
        params.add("must_os", "WINDOWS_PREINSTALLED");
        params.add("must_cpuTier", "2");
        params.add("want_cpuTier", "3");
        params.add("must_ram", "16");
        params.add("want_ram", "32");
        params.add("want_storage", "1024");
        params.add("want_asTier", "2");
        NeedsParseResult parsed = service.parseForm(params);
        assertThat(parsed.valid()).isTrue();
        assertThat(parsed.needs().changes())
                .anyMatch(change -> change.field().equals("ram")
                        && change.level().equals("WANT") && java.util.Objects.equals(change.value(), 32L));
        assertThat(service.toQueryParams(parsed.needs()).get("set")).contains("ram:WANT:32");
    }

    @Test
    void removesAlsoCategoryWithSamePurposeAsPrimaryCategory() {
        NeedsParseResult parsed = service.parse(Map.of(
                "category", List.of("COMMUTER"),
                "also", List.of("OFFICE", "LIGHT_GAME"),
                "budget", List.of("1500000")), true);
        assertThat(parsed.valid()).isTrue();
        assertThat(parsed.needs().also()).containsExactly("LIGHT_GAME");
        var template = parsed.needs().completedTemplate(catalog);
        assertThat(template.fields().get("screenMin").must()).isNull();
        assertThat(template.fields().get("screenMin").want()).isNull();
    }

    @Test
    void parsesOffAndLevelOffAndRejectsWrongValues() {
        NeedsParseResult parsed = service.parse(Map.of(
                "category", List.of("COMMUTER"),
                "budget", List.of("1500000"),
                "set", List.of("weight:OFF", "asTier:MUST:2", "ram:WANT:OFF")), true);
        assertThat(parsed.valid()).isTrue();
        assertThat(parsed.needs().changes()).hasSize(3);

        NeedsParseResult invalid = service.parse(Map.of(
                "category", List.of("NOPE"),
                "budget", List.of("0"),
                "set", List.of("weight:MUST:99", "unknown:MUST:1", "ram:MAYBE:16")), true);
        assertThat(invalid.valid()).isFalse();
        assertThat(invalid.errors()).anyMatch(message -> message.contains("예산"))
                .anyMatch(message -> message.contains("쓰는 일"))
                .anyMatch(message -> message.contains("무게"))
                .anyMatch(message -> message.contains("조건 이름"));
    }

    @Test
    void serializesAndParsesGuessLevelAsCategoryPreference() {
        NeedsParseResult parsed = service.parse(Map.of(
                "category", List.of("STUDENT"),
                "budget", List.of("1500000"),
                "set", List.of("battery:GUESS:75")), true);
        assertThat(parsed.valid()).isTrue();
        assertThat(parsed.needs().changes()).anySatisfy(change -> {
            assertThat(change.field()).isEqualTo("battery");
            assertThat(change.level()).isEqualTo("GUESS");
            assertThat(change.value()).isEqualTo(75L);
        });
        var template = parsed.needs().completedTemplate(catalog);
        assertThat(template.fields().get("battery").must()).isNull();
        assertThat(template.fields().get("battery").want()).isEqualTo(75L);
        assertThat(template.fields().get("battery").source()).isEqualTo("CATEGORY");
        assertThat(ConditionUrls.withConditions("/recommends/result", service.toQueryParams(parsed.needs())))
                .isEqualTo("/recommends/result?category=STUDENT&budget=1500000&set=battery:GUESS:75");
    }

    @Test
    void legacyConversionMapsPurposeCarryOsAndMustLevels() {
        NeedsParseResult legacy = service.parse(Map.of(
                "budget", List.of("1200000"),
                "purpose", List.of("DOCUMENT"),
                "also", List.of("VIDEO_EDIT"),
                "carry", List.of("DAILY"),
                "os", List.of("WINDOWS_PREINSTALLED"),
                "maxWeight", List.of("1.3"),
                "minRam", List.of("16"),
                "minStorage", List.of("512"),
                "must", List.of("weight", "ram")), true);
        assertThat(legacy.valid()).isTrue();
        assertThat(legacy.legacy()).isTrue();
        RecommendationNeeds needs = legacy.needs();
        assertThat(needs.category()).isEqualTo("STUDENT");
        assertThat(needs.also()).containsExactly("VIDEO");
        Map<String, List<String>> params = service.toQueryParams(needs);
        assertThat(ConditionUrls.withConditions("/recommends/result", params))
                .contains("category=STUDENT", "also=VIDEO", "budget=1200000")
                .contains("set=weight:MUST:1.3", "set=ram:MUST:16", "set=storage:WANT:512",
                        "set=carry:MUST:DAILY", "set=os:MUST:WINDOWS_PREINSTALLED")
                .doesNotContain("purpose=", "maxWeight=", "minRam=", "must=");
    }
}
