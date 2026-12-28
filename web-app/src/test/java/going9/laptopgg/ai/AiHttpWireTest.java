package going9.laptopgg.ai;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class AiHttpWireTest {

    @Test
    void sendsTemplateRequestAndRecordsUsage() {
        String input = "대학생이고 예산 120만원이에요. 램은 32GB면 좋아요";
        String modelContent = AiTestSupport.draftJson(
                "STUDENT", 1_200_000, "예산 120만원이에요",
                new NeedsTemplateDraft.ChangeDraft("ram", "32", "MUST", "램은 32GB면 좋아요"));
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                AiTestSupport.chatResponse(modelContent))) {
            fixture.props.setModel("");
            InterpretedNeeds result = fixture.needs.interpret(input, "client");

            assertThat(result.succeeded()).isTrue();
            assertThat(result.category()).isEqualTo("STUDENT");
            assertThat(result.budgetWon()).isEqualTo(1_200_000);
            assertThat(result.changes()).hasSize(1);
            assertThat(result.changes().get(0).field()).isEqualTo("ram");

            assertThat(fixture.model.calls()).isEqualTo(1);
            AiTestSupport.RecordedRequest request = fixture.model.requests().get(0);
            assertThat(request.method()).isEqualTo("POST");
            assertThat(request.path()).isEqualTo("/v1/chat/completions");
            assertThat(request.header("Authorization")).isEqualTo("Bearer test-key");
            assertThat(request.header("Content-Type")).startsWith("application/json");
            JsonNode sent = request.json();
            assertThat(sent.get("model").asString()).isEqualTo("gpt-6-luna");
            assertThat(sent.get("max_completion_tokens").asInt()).isEqualTo(800);
            assertThat(sent.get("store").asBoolean()).isFalse();
            String systemPrompt = sent.at("/messages/0/content").asString();
            assertThat(systemPrompt)
                    .contains("노트북 추천 사이트에서 사용자의 문장을 읽고 조건 양식을 채운다.")
                    .contains("\"fields\"")
                    .contains("\"categories\"")
                    .doesNotContain("\"options\"")
                    .doesNotContain("\"label\"")
                    .doesNotContain("quoteWords");
            assertThat(sent.at("/messages/1/content").asString()).isEqualTo(input);
            assertThat(sent.at("/response_format/json_schema/schema/properties/category/enum").toString())
                    .contains("STUDENT");
            assertThat(sent.at("/response_format/json_schema/schema/required").toString())
                    .contains("category", "also", "budget", "changes", "unmatched");

            AiUsageStore.UsageRow row = fixture.store.usageByFeatureBetween(
                    AiText.seoulToday(fixture.clock), AiText.seoulToday(fixture.clock)).get(0);
            assertThat(row.feature()).isEqualTo("needs_template");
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
    void retryableStatusIsHedgedOnceAndLogsOnlyStatus() {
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

            assertThat(result.succeeded()).isFalse();
            assertThat(fixture.model.calls()).isEqualTo(2);
            String logged = logs.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .collect(Collectors.joining("\n"));
            assertThat(logged).contains("HTTP 429", "hedged=true")
                    .doesNotContain(input, "test-key", "secret-response-body");
            assertThat(logs.list).allMatch(event -> event.getThrowableProxy() == null);

            AiUsageStore.UsageRow row = fixture.store.usageByFeatureBetween(
                    AiText.seoulToday(fixture.clock), AiText.seoulToday(fixture.clock)).get(0);
            assertThat(row.calls()).isEqualTo(2);
            assertThat(row.failures()).isEqualTo(2);
            assertThat(row.costMicroUsd()).isEqualTo(fixture.tracker.estimateMaxCostMicros() * 2);
        }
    }

    @Test
    void refusalEmptyTruncatedAndInvalidResponsesFailWithoutRetry() {
        String validContent = AiTestSupport.emptyDraftJson();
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

                assertThat(result.succeeded()).as(failure.body()).isFalse();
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
    void slowResponseBodyIsHedgedAndUsesFirstSuccessfulAnswer() {
        String input = "예산 120만원 비밀문장";
        String slowBody = AiTestSupport.chatResponse(AiTestSupport.emptyDraftJson(), 100, 20L, 50).body();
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

            assertThat(elapsed).isLessThan(Duration.ofMillis(5_000));
            assertThat(result.succeeded()).isTrue();
            assertThat(fixture.model.calls()).isEqualTo(2);
            String logged = logs.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .collect(Collectors.joining("\n"));
            assertThat(logged).doesNotContain(input, "test-key", "budgetWon");
            assertThat(logs.list).allMatch(event -> event.getThrowableProxy() == null);
            AiUsageStore.UsageRow row = fixture.store.usageByFeatureBetween(
                    AiText.seoulToday(fixture.clock), AiText.seoulToday(fixture.clock)).get(0);
            assertThat(row.calls()).isEqualTo(2);
            assertThat(row.failures()).isEqualTo(1);
            assertThat(row.outputTokens()).isEqualTo(50);
            assertThat(row.costMicroUsd()).isEqualTo(
                    fixture.tracker.estimateMaxCostMicros() + fixture.tracker.costMicros(100, 20, 50));
        }
    }

    @Test
    void invalidGeneratedJsonRecordsActualTokenUsageIncludingCachedInput() {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                AiTestSupport.chatResponse("{\"category\":", 100, 20, 50))) {
            InterpretedNeeds result = fixture.needs.interpret("예산 120만원 대학생", "client");

            assertThat(result.succeeded()).isFalse();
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
