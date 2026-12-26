package going9.laptopgg.ai;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;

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
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(prompt -> {
            called.countDown();
            try {
                release.await(1, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            return AiTestSupport.chatResponse(AiTestSupport.emptyNeedsJson(), 80, 0L, 12);
        })) {
            ListAppender<ILoggingEvent> appender = captureAiClientLogs();
            AiWarmup warmup = new AiWarmup(fixture.client);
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
            Prompt prompt = fixture.model.prompts().get(0);
            assertThat(prompt.getUserMessage().getText()).isEqualTo(AiWarmup.SENTENCE);
            OpenAiChatOptions options = (OpenAiChatOptions) prompt.getOptions();
            assertThat(options.getTimeout()).isEqualTo(AiProperties.WARMUP_TIMEOUT);
            assertThat(options.getTimeout()).isEqualTo(Duration.ofSeconds(20));

            List<AiUsageStore.UsageRow> rows = fixture.store.usageByFeatureForDate(
                    AiText.seoulToday(fixture.clock));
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
                    .contains("success=true");

            for (int i = 0; i < 30; i++) {
                assertThat(fixture.limiter.tryAcquire("visitor-" + i)).as("slot " + i).isTrue();
            }
            assertThat(fixture.limiter.tryAcquire("visitor-30")).isFalse();
        }
    }

    @Test
    void warmupSkipsWhenAiIsDisabledOrKeyIsMissing() throws Exception {
        try (AiTestSupport.Fixture disabled = AiTestSupport.Fixture.disabled(prompt -> {
            throw new AssertionError("disabled AI must not be called");
        })) {
            ListAppender<ILoggingEvent> appender = captureAiClientLogs();
            try {
                new AiWarmup(disabled.client).onApplicationReady();
                Thread.sleep(50);
            } finally {
                detachAiClientLogs(appender);
            }
            assertThat(disabled.model.calls()).isZero();
            assertThat(summaryLines(appender)).isEmpty();
            assertThat(disabled.store.usageByFeatureForDate(AiText.seoulToday(disabled.clock))).isEmpty();
        }

        try (AiTestSupport.Fixture keyless = AiTestSupport.Fixture.keyless(prompt -> {
            throw new AssertionError("keyless AI must not be called");
        })) {
            ListAppender<ILoggingEvent> appender = captureAiClientLogs();
            try {
                new AiWarmup(keyless.client).onApplicationReady();
                Thread.sleep(50);
            } finally {
                detachAiClientLogs(appender);
            }
            assertThat(keyless.model.calls()).isZero();
            assertThat(summaryLines(appender)).isEmpty();
            assertThat(keyless.store.usageByFeatureForDate(AiText.seoulToday(keyless.clock))).isEmpty();
        }
    }

    @Test
    void warmupFailureDoesNotEscapeAndRecordsFailureUsage() {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(prompt -> {
            throw new RuntimeException("boom");
        })) {
            ListAppender<ILoggingEvent> appender = captureAiClientLogs();
            try {
                assertThatCode(() -> new AiWarmup(fixture.client).attempt()).doesNotThrowAnyException();
            } finally {
                detachAiClientLogs(appender);
            }

            assertThat(fixture.model.calls()).isEqualTo(1);
            List<AiUsageStore.UsageRow> rows = fixture.store.usageByFeatureForDate(
                    AiText.seoulToday(fixture.clock));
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
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(prompt -> {
            try {
                Thread.sleep(120);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            return AiTestSupport.chatResponse(AiTestSupport.emptyNeedsJson(), 50, 0L, 9);
        })) {
            fixture.props.setTimeout(Duration.ofMillis(40));

            new AiWarmup(fixture.client).attempt();

            assertThat(fixture.model.calls()).isEqualTo(1);
            List<AiUsageStore.UsageRow> rows = fixture.store.usageByFeatureForDate(
                    AiText.seoulToday(fixture.clock));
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
