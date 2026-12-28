package going9.laptopgg.ai;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class AiWarmupTest {

    @Test
    void warmupRunsOnceInBackgroundWithOwnTimeoutRecordsUsageAndSkipsLimiter() throws Exception {
        CountDownLatch called = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request -> {
            called.countDown();
            try {
                release.await(1, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            return AiTestSupport.chatResponse(AiTestSupport.emptyDraftJson(), 80, 0L, 12);
        })) {
            ListAppender<ILoggingEvent> appender = captureAiClientLogs();
            AiWarmup warmup = new AiWarmup(fixture.client, fixture.catalog);
            try {
                warmup.onApplicationReady();
                assertThat(called.await(1, TimeUnit.SECONDS)).isTrue();
                warmup.onApplicationReady();
                release.countDown();
                waitFor(() -> !summaryLines(appender).isEmpty(), 2_000);
            } finally {
                release.countDown();
                detachAiClientLogs(appender);
            }

            assertThat(fixture.model.calls()).isEqualTo(1);
            var request = fixture.model.requests().get(0);
            assertThat(request.path()).isEqualTo("/v1/chat/completions");
            var messages = request.json().get("messages");
            assertThat(messages.get(0).get("role").asString()).isEqualTo("system");
            assertThat(messages.get(1).get("role").asString()).isEqualTo("user");
            assertThat(messages.get(1).get("content").asString()).isEqualTo(AiWarmup.SENTENCE);
            assertThat(request.json().get("store").asBoolean()).isFalse();
            assertThat(request.json().get("response_format").get("json_schema").get("schema"))
                    .isEqualTo(AiTestSupport.MAPPER.readTree(fixture.catalog.schemaJson()));
            assertThat(request.json().get("max_completion_tokens").asInt()).isEqualTo(800);
            assertThat(AiProperties.WARMUP_TIMEOUT).isEqualTo(Duration.ofSeconds(20));

            List<AiUsageStore.UsageRow> rows = fixture.store.usageByFeatureBetween(
                    AiText.seoulToday(fixture.clock), AiText.seoulToday(fixture.clock));
            assertThat(rows).hasSize(1);
            AiUsageStore.UsageRow row = rows.get(0);
            assertThat(row.feature()).isEqualTo("warmup");
            assertThat(row.calls()).isEqualTo(1);
            assertThat(row.failures()).isZero();
            assertThat(row.outputTokens()).isEqualTo(12);
            assertThat(row.costMicroUsd()).isGreaterThan(0);

            List<String> summaries = summaryLines(appender);
            assertThat(summaries).hasSize(1);
            assertThat(summaries.get(0))
                    .contains("feature=warmup")
                    .containsPattern("durationMs=\\d+")
                    .contains("outputTokens=12")
                    .contains("success=true")
                    .contains("hedged=false");

            for (int i = 0; i < 30; i++) {
                assertThat(fixture.limiter.tryAcquire("visitor-" + i)).as("slot " + i).isTrue();
            }
            assertThat(fixture.limiter.tryAcquire("visitor-30")).isFalse();
        }
    }

    @Test
    void warmupDoesNotHedgeSlowResponse() {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                AiTestSupport.FakeResponse.delayed(
                        AiTestSupport.chatResponse(AiTestSupport.emptyDraftJson(), 50, 0L, 9).body(),
                        Duration.ZERO, Duration.ofMillis(2_300)))) {
            ListAppender<ILoggingEvent> appender = captureAiClientLogs();
            try {
                new AiWarmup(fixture.client, fixture.catalog).attempt();
            } finally {
                detachAiClientLogs(appender);
            }

            assertThat(fixture.model.calls()).isEqualTo(1);
            List<AiUsageStore.UsageRow> rows = fixture.store.usageByFeatureBetween(
                    AiText.seoulToday(fixture.clock), AiText.seoulToday(fixture.clock));
            assertThat(rows).hasSize(1);
            assertThat(rows.get(0).calls()).isEqualTo(1);
            assertThat(rows.get(0).failures()).isZero();
            assertThat(summaryLines(appender)).hasSize(1);
            assertThat(summaryLines(appender).get(0))
                    .contains("feature=warmup", "hedged=false", "success=true");
        }
    }

    @Test
    void warmupSkipsWhenAiIsDisabledOrKeyIsMissing() throws Exception {
        try (AiTestSupport.Fixture disabled = AiTestSupport.Fixture.disabled(request -> {
            throw new AssertionError("disabled AI must not be called");
        })) {
            ListAppender<ILoggingEvent> appender = captureAiClientLogs();
            try {
                new AiWarmup(disabled.client, disabled.catalog).onApplicationReady();
                Thread.sleep(50);
            } finally {
                detachAiClientLogs(appender);
            }
            assertThat(disabled.model.calls()).isZero();
            assertThat(summaryLines(appender)).isEmpty();
            assertThat(disabled.store.usageByFeatureBetween(
                    AiText.seoulToday(disabled.clock), AiText.seoulToday(disabled.clock))).isEmpty();
        }

        try (AiTestSupport.Fixture keyless = AiTestSupport.Fixture.keyless(request -> {
            throw new AssertionError("keyless AI must not be called");
        })) {
            ListAppender<ILoggingEvent> appender = captureAiClientLogs();
            try {
                new AiWarmup(keyless.client, keyless.catalog).onApplicationReady();
                Thread.sleep(50);
            } finally {
                detachAiClientLogs(appender);
            }
            assertThat(keyless.model.calls()).isZero();
            assertThat(summaryLines(appender)).isEmpty();
            assertThat(keyless.store.usageByFeatureBetween(
                    AiText.seoulToday(keyless.clock), AiText.seoulToday(keyless.clock))).isEmpty();
        }
    }

    @Test
    void warmupFailureDoesNotEscapeAndRecordsFailureUsage() {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request -> {
            throw new RuntimeException("boom");
        })) {
            ListAppender<ILoggingEvent> appender = captureAiClientLogs();
            try {
                assertThatCode(() -> new AiWarmup(fixture.client, fixture.catalog).attempt()).doesNotThrowAnyException();
            } finally {
                detachAiClientLogs(appender);
            }

            assertThat(fixture.model.calls()).isEqualTo(1);
            List<AiUsageStore.UsageRow> rows = fixture.store.usageByFeatureBetween(
                    AiText.seoulToday(fixture.clock), AiText.seoulToday(fixture.clock));
            assertThat(rows).hasSize(1);
            assertThat(rows.get(0).feature()).isEqualTo("warmup");
            assertThat(rows.get(0).calls()).isEqualTo(1);
            assertThat(rows.get(0).failures()).isEqualTo(1);
            assertThat(summaryLines(appender)).hasSize(1);
            assertThat(summaryLines(appender).get(0))
                    .contains("feature=warmup")
                    .contains("success=false")
                    .doesNotContain(AiWarmup.SENTENCE);
        }
    }

    @Test
    void warmupIsNotLimitedByTheFiveSecondCallTimeout() {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request -> {
            try {
                Thread.sleep(120);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            return AiTestSupport.chatResponse(AiTestSupport.emptyDraftJson(), 50, 0L, 9);
        })) {
            fixture.props.setTimeout(Duration.ofMillis(40));

            new AiWarmup(fixture.client, fixture.catalog).attempt();

            assertThat(fixture.model.calls()).isEqualTo(1);
            List<AiUsageStore.UsageRow> rows = fixture.store.usageByFeatureBetween(
                    AiText.seoulToday(fixture.clock), AiText.seoulToday(fixture.clock));
            assertThat(rows).hasSize(1);
            assertThat(rows.get(0).calls()).isEqualTo(1);
            assertThat(rows.get(0).failures()).isZero();
            assertThat(rows.get(0).outputTokens()).isEqualTo(9);
        }
    }

    private static void waitFor(Check check, long timeoutMillis) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        while (!check.ok() && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }
    }

    @FunctionalInterface
    private interface Check {
        boolean ok();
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
}
