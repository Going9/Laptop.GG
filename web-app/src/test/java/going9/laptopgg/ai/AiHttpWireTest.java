package going9.laptopgg.ai;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class AiHttpWireTest {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    @Test
    void sendsSavedRequestBodyAndHeadersToLocalHttpServer() throws Exception {
        String modelContent = AiTestSupport.needsJson(
                1_200_000, "DOCUMENT", "[\"LIGHT_GAME\"]", "DAILY", null, null,
                null, null, null);
        String expectedBody;
        try (var stream = getClass().getResourceAsStream("/ai/request-body.json")) {
            assertThat(stream).isNotNull();
            expectedBody = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }

        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                AiTestSupport.chatResponse(modelContent))) {
            fixture.props.setModel("");

            InterpretedNeeds result = fixture.needs.interpret("예산 120만원 대학생 롤", "client");

            assertThat(result.source()).isEqualTo(Source.AI);
            assertThat(result.budgetWon()).isEqualTo(1_200_000);
            assertThat(result.primaryPurpose()).isEqualTo(going9.laptopgg.recommendation.Purpose.DOCUMENT);
            assertThat(result.secondaryPurposes()).containsExactly(going9.laptopgg.recommendation.Purpose.LIGHT_GAME);

            assertThat(fixture.model.calls()).isEqualTo(1);
            AiTestSupport.RecordedRequest request = fixture.model.requests().get(0);
            assertThat(request.method()).isEqualTo("POST");
            assertThat(request.path()).isEqualTo("/v1/chat/completions");
            assertThat(request.header("Authorization")).isEqualTo("Bearer test-key");
            assertThat(request.header("Content-Type")).startsWith("application/json");
            assertThat(MAPPER.readTree(request.body())).isEqualTo(MAPPER.readTree(expectedBody));

            JsonNode sent = MAPPER.readTree(request.body());
            assertThat(sent.get("model").asString()).isEqualTo("gpt-6-luna");
            assertThat(sent.get("store").isBoolean()).isTrue();
            assertThat(sent.get("store").asBoolean()).isFalse();

            AiUsageStore.UsageRow row = fixture.store.usageByFeatureBetween(
                    AiText.seoulToday(fixture.clock), AiText.seoulToday(fixture.clock)).get(0);
            assertThat(row.feature()).isEqualTo("needs");
            assertThat(row.calls()).isEqualTo(1);
            assertThat(row.failures()).isZero();
            assertThat(row.inputTokens()).isEqualTo(100);
            assertThat(row.outputTokens()).isEqualTo(50);
            assertThat(row.costMicroUsd()).isEqualTo(33);
            long cachedInputTokens = fixture.jdbc.sql("select cached_input_tokens from ai_usage")
                    .query((rs, rowNum) -> rs.getLong(1))
                    .single();
            assertThat(cachedInputTokens).isEqualTo(20L);
        }
    }

    @Test
    void non200ResponseFallsBackToRulesWithoutRetryAndLogsOnlyStatus() {
        String input = "예산 120만원 아주비밀문장";
        String responseBody = "Too Many Requests secret-response-body test-key " + input;
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                AiTestSupport.FakeResponse.status(429, responseBody))) {
            ListAppender<ILoggingEvent> logs = captureAiClientLogs();
            InterpretedNeeds result;
            try {
                result = fixture.needs.interpret(input, "client");
            } finally {
                detachAiClientLogs(logs);
            }

            assertThat(result.source()).isEqualTo(Source.RULES);
            assertThat(result.budgetWon()).isEqualTo(1_200_000);
            assertThat(fixture.model.calls()).isEqualTo(1);
            String logged = logs.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .collect(Collectors.joining("\n"));
            assertThat(logged).contains("HTTP 429")
                    .doesNotContain(input, "test-key", "secret-response-body");
            assertThat(logs.list).allMatch(event -> event.getThrowableProxy() == null);

            AiUsageStore.UsageRow row = fixture.store.usageByFeatureBetween(
                    AiText.seoulToday(fixture.clock), AiText.seoulToday(fixture.clock)).get(0);
            assertThat(row.calls()).isEqualTo(1);
            assertThat(row.failures()).isEqualTo(1);
            assertThat(row.costMicroUsd()).isEqualTo(fixture.tracker.estimateMaxCostMicros());
        }
    }

    @Test
    void refusalEmptyTruncatedAndInvalidResponsesFallBackToRulesWithoutRetry() {
        String validContent = AiTestSupport.needsJson(
                1_200_000, "DOCUMENT", null, null, null, null, null, null, null);
        java.util.List<AiTestSupport.FakeResponse> failures = java.util.List.of(
                AiTestSupport.rawChoiceResponse(validContent, "refused", "stop", 10, 0, 5),
                AiTestSupport.rawChoiceResponse("", null, "stop", 10, 0, 0),
                AiTestSupport.rawChoiceResponse(null, null, "length", 10, 0, 5),
                AiTestSupport.rawChoiceResponse("not-json", null, "stop", 10, 2, 5),
                AiTestSupport.FakeResponse.ok("<html>not json</html>"),
                AiTestSupport.FakeResponse.ok("{}"));

        for (AiTestSupport.FakeResponse failure : failures) {
            try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request -> failure)) {
                ListAppender<ILoggingEvent> logs = captureAiClientLogs();
                InterpretedNeeds result;
                try {
                    result = fixture.needs.interpret("예산 120만원 대학생", "client");
                } finally {
                    detachAiClientLogs(logs);
                }

                assertThat(result.source()).as(failure.body()).isEqualTo(Source.RULES);
                assertThat(result.budgetWon()).isEqualTo(1_200_000);
                assertThat(fixture.model.calls()).as(failure.body()).isEqualTo(1);
                String logged = logs.list.stream()
                        .map(ILoggingEvent::getFormattedMessage)
                        .collect(Collectors.joining("\n"));
                assertThat(logged).doesNotContain("예산 120만원", "test-key", "<html>", "not-json");
                assertThat(logs.list).allMatch(event -> event.getThrowableProxy() == null);

                AiUsageStore.UsageRow row = fixture.store.usageByFeatureBetween(
                        AiText.seoulToday(fixture.clock), AiText.seoulToday(fixture.clock)).get(0);
                assertThat(row.calls()).isEqualTo(1);
                assertThat(row.failures()).isEqualTo(1);
            }
        }
    }

    @Test
    void timeoutCoversSlowResponseBodyAndFallsBackWithoutRetry() {
        String input = "예산 120만원 비밀문장";
        String slowBody = AiTestSupport.chatResponse(
                AiTestSupport.emptyNeedsJson(), 100, 20L, 50).body();
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                AiTestSupport.FakeResponse.delayed(slowBody, Duration.ZERO, Duration.ofSeconds(3)))) {
            fixture.props.setTimeout(Duration.ofMillis(500));
            ListAppender<ILoggingEvent> logs = captureAiClientLogs();
            long started = System.nanoTime();
            InterpretedNeeds result;
            try {
                result = fixture.needs.interpret(input, "client");
            } finally {
                detachAiClientLogs(logs);
            }
            Duration elapsed = Duration.ofNanos(System.nanoTime() - started);

            assertThat(elapsed).isLessThan(Duration.ofMillis(2_500));
            assertThat(result.source()).isEqualTo(Source.RULES);
            assertThat(fixture.model.calls()).isEqualTo(1);
            String logged = logs.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .collect(Collectors.joining("\n"));
            assertThat(logged).contains("TimeoutException")
                    .doesNotContain(input, "test-key", "budgetWon");
            assertThat(logs.list).allMatch(event -> event.getThrowableProxy() == null);
            AiUsageStore.UsageRow row = fixture.store.usageByFeatureBetween(
                    AiText.seoulToday(fixture.clock), AiText.seoulToday(fixture.clock)).get(0);
            assertThat(row.calls()).isEqualTo(1);
            assertThat(row.failures()).isEqualTo(1);
            assertThat(row.costMicroUsd()).isEqualTo(fixture.tracker.estimateMaxCostMicros());
        }
    }

    @Test
    void invalidGeneratedJsonRecordsActualTokenUsageIncludingCachedInput() {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                AiTestSupport.chatResponse("{\"budgetWon\":", 100, 20, 50))) {
            InterpretedNeeds result = fixture.needs.interpret("예산 120만원 대학생", "client");

            assertThat(result.source()).isEqualTo(Source.RULES);
            assertThat(fixture.model.calls()).isEqualTo(1);
            AiUsageStore.UsageRow row = fixture.store.usageByFeatureBetween(
                    AiText.seoulToday(fixture.clock), AiText.seoulToday(fixture.clock)).get(0);
            assertThat(row.calls()).isEqualTo(1);
            assertThat(row.failures()).isEqualTo(1);
            assertThat(row.inputTokens()).isEqualTo(100);
            assertThat(row.outputTokens()).isEqualTo(50);
            assertThat(row.costMicroUsd()).isEqualTo(33);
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
}
