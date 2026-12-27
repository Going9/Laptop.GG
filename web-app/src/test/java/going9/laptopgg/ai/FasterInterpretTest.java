package going9.laptopgg.ai;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import going9.laptopgg.recommendation.Carry;
import going9.laptopgg.recommendation.Purpose;
import going9.laptopgg.web.HomePageController;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FasterInterpretTest {

    @Test
    void homeExamplePromptsUseFixedAnswersWithoutAiCallOrUsage() throws Exception {
        Field field = HomePageController.class.getDeclaredField("EXAMPLE_PROMPTS");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<HomePageController.ExamplePrompt> examples =
                (List<HomePageController.ExamplePrompt>) field.get(null);
        List<String> prompts = examples.stream().map(HomePageController.ExamplePrompt::text).toList();

        assertThat(examples).extracting(HomePageController.ExamplePrompt::label)
                .containsExactly("100만원 대학생", "170만원 코딩", "150만원 사진");
        assertThat(ExampleNeeds.prompts()).containsExactlyInAnyOrderElementsOf(prompts);

        record Expected(int budgetWon, Purpose primary, List<Purpose> secondary, Carry carry) {
        }
        Map<String, Expected> expected = Map.of(
                "대학생이고 매일 통학해요. 문서 작업과 가끔 롤을 해요. 예산은 100만원이에요.",
                new Expected(1_000_000, Purpose.DOCUMENT, List.of(Purpose.LIGHT_GAME), Carry.DAILY),
                "재택근무를 주로 하고 가끔 출장을 가요. 코딩을 해요. 예산은 170만원이에요.",
                new Expected(1_700_000, Purpose.CODING, List.of(), Carry.SOMETIMES),
                "사진 보정을 자주 해요. 가끔 들고 다녀요. 예산은 150만원이에요.",
                new Expected(1_500_000, Purpose.PHOTO_DESIGN, List.of(), Carry.SOMETIMES));

        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(prompt -> {
            throw new AssertionError("example prompt must not call the model");
        })) {
            for (String prompt : prompts) {
                Expected want = expected.get(prompt);
                InterpretedNeeds first = fixture.needs.interpret("  " + prompt + "  ", "client");
                InterpretedNeeds second = fixture.needs.interpret(prompt, "client");

                for (InterpretedNeeds result : List.of(first, second)) {
                    assertThat(result.source()).isEqualTo(Source.AI);
                    assertThat(result.budgetWon()).isEqualTo(want.budgetWon());
                    assertThat(result.primaryPurpose()).isEqualTo(want.primary());
                    assertThat(result.secondaryPurposes()).containsExactlyElementsOf(want.secondary());
                    assertThat(result.carry()).isEqualTo(want.carry());
                    assertThat(result.allowedOs()).isEmpty();
                    assertThat(result.questions()).containsExactly(Question.OS);
                }
            }
            assertThat(fixture.model.calls()).isZero();
            assertThat(fixture.store.usageByFeatureBetween(
                    AiText.seoulToday(fixture.clock), AiText.seoulToday(fixture.clock))).isEmpty();
        }
    }

    @Test
    void needsSchemaOnlyAsksForJudgmentFields() {
        assertThat(AiNeedsDraft.class.getRecordComponents())
                .extracting(component -> component.getName())
                .containsExactly(
                        "budgetWon", "primaryPurpose", "secondaryPurposes", "carry", "allowedOs",
                        "hasWindowsLicense", "priority", "ramUpgradeable", "must");
    }

    @Test
    void aiTimeoutDefaultsToFiveSeconds() throws Exception {
        assertThat(AiProperties.DEFAULT_TIMEOUT).isEqualTo(Duration.ofSeconds(5));
        assertThat(new AiProperties().effectiveTimeout()).isEqualTo(Duration.ofSeconds(5));
        try (var stream = getClass().getResourceAsStream("/application.yml")) {
            assertThat(stream).isNotNull();
            String yaml = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            assertThat(yaml).contains("LAPTOPGG_AI_TIMEOUT:5s")
                    .doesNotContain("LAPTOPGG_AI_TIMEOUT:8s")
                    .contains("api-key: ${OPENAI_API_KEY:}")
                    .doesNotContain("spring:\n  ai:", "org.springframework.ai", "LAPTOPGG_AI_STORE");
        }
    }

    @Test
    void successfulAiCallLogsDurationOutputTokensAndSuccessWithoutInputOrAnswer() {
        String input = "예산 120만원 아주비밀입력";
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(prompt ->
                AiTestSupport.chatResponse(AiTestSupport.emptyNeedsJson(), 100, 20L, 37))) {
            ListAppender<ILoggingEvent> appender = captureAiClientLogs();
            try {
                InterpretedNeeds result = fixture.needs.interpret(input, "client");
                assertThat(result.source()).isEqualTo(Source.AI);
            } finally {
                detachAiClientLogs(appender);
            }

            List<String> summaries = summaryLines(appender);
            assertThat(summaries).hasSize(1);
            String line = summaries.get(0);
            assertThat(line)
                    .contains("feature=needs")
                    .containsPattern("durationMs=\\d+")
                    .contains("outputTokens=37")
                    .contains("success=true")
                    .doesNotContain(input, "아주비밀", "budgetWon", "primaryPurpose")
                    .doesNotContain("\n");
        }
    }

    @Test
    void failedAiCallLogsDurationZeroOutputTokensAndFailureWithoutInput() {
        String input = "예산 120만원 비밀문장";
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(prompt -> {
            try {
                Thread.sleep(300);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            return AiTestSupport.chatResponse(AiTestSupport.emptyNeedsJson());
        })) {
            fixture.props.setTimeout(Duration.ofMillis(40));
            ListAppender<ILoggingEvent> appender = captureAiClientLogs();
            try {
                InterpretedNeeds result = fixture.needs.interpret(input, "client");
                assertThat(result.source()).isEqualTo(Source.RULES);
            } finally {
                detachAiClientLogs(appender);
            }

            List<String> summaries = summaryLines(appender);
            assertThat(summaries).hasSize(1);
            String line = summaries.get(0);
            assertThat(line)
                    .contains("feature=needs")
                    .containsPattern("durationMs=\\d+")
                    .contains("outputTokens=0")
                    .contains("success=false")
                    .doesNotContain(input, "비밀");
        }
    }

    private static ListAppender<ILoggingEvent> captureAiClientLogs() {
        Logger logger = (Logger) LoggerFactory.getLogger(AiClient.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        return appender;
    }

    private static void detachAiClientLogs(ListAppender<ILoggingEvent> appender) {
        Logger logger = (Logger) LoggerFactory.getLogger(AiClient.class);
        logger.detachAppender(appender);
    }

    private static List<String> summaryLines(ListAppender<ILoggingEvent> appender) {
        return appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .filter(message -> message.startsWith("AI call:"))
                .toList();
    }

    @Test
    void interpretsFiveHundredCharactersWithinFiftyMilliseconds() {
        String sample = "롤과 배그, 포토샵과 프리미어, 유튜브 편집, 예산은 150만원, "
                + "학교 왔다갔다, 윈도우 말고 맥북, 램 16GB, 저장공간 512GB, 1.5kg, 14인치 ";
        StringBuilder builder = new StringBuilder();
        while (builder.length() < 500) {
            builder.append(sample);
        }
        String text = builder.substring(0, 500);
        for (int i = 0; i < 5; i++) {
            NeedsRules.interpret(text);
        }
        long started = System.nanoTime();
        NeedsRules.interpret(text);
        long elapsedMillis = (System.nanoTime() - started) / 1_000_000;
        assertThat(elapsedMillis).isLessThan(50);
    }
}
