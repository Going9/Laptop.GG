package going9.laptopgg.ai;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import going9.laptopgg.advice.CategoryPriceService;
import going9.laptopgg.advice.NeedsQueryService;
import going9.laptopgg.catalog.PublicCatalog;
import going9.laptopgg.insight.InsightRecorder;
import going9.laptopgg.web.HomePageController;
import going9.laptopgg.web.MyQuestions;
import going9.laptopgg.web.UnmatchedCookieService;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.view.RedirectView;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class NeedsTemplateHedgingTest {
    private static final String STUDENT = "{\"category\":\"STUDENT\",\"also\":[],\"budget\":null,"
            + "\"changes\":[],\"unmatched\":[]}";
    private static final String OFFICE = "{\"category\":\"OFFICE\",\"also\":[],\"budget\":null,"
            + "\"changes\":[],\"unmatched\":[]}";
    private static final String INPUT = "아주비밀 입력 문장";

    @Test
    void usesSecondAnswerWhenFirstIsSlowAndCountsRateLimitOnce() {
        AtomicInteger calls = new AtomicInteger();
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                calls.incrementAndGet() == 1
                        ? AiTestSupport.FakeResponse.delayed(
                                AiTestSupport.chatResponse(OFFICE).body(), Duration.ofMillis(2_600), Duration.ZERO)
                        : AiTestSupport.chatResponse(STUDENT))) {
            for (int i = 0; i < 8; i++) {
                assertThat(fixture.limiter.tryAcquire("client")).isTrue();
            }
            ListAppender<ILoggingEvent> logs = captureAiClientLogs();
            long started = System.nanoTime();
            Optional<NeedsTemplateDraft> result;
            try {
                result = callTemplate(fixture, true);
            } finally {
                detachAiClientLogs(logs);
            }
            Duration elapsed = Duration.ofNanos(System.nanoTime() - started);

            assertThat(result).isPresent();
            assertThat(result.get().category()).isEqualTo("STUDENT");
            assertThat(fixture.model.calls()).isEqualTo(2);
            assertThat(elapsed).isGreaterThanOrEqualTo(Duration.ofMillis(1_800));
            assertThat(elapsed).isLessThan(Duration.ofMillis(2_500));
            assertThat(fixture.limiter.tryAcquire("client")).isTrue();
            assertThat(fixture.limiter.tryAcquire("client")).isFalse();

            long estimate = fixture.tracker.estimateMaxCostMicros();
            long actual = fixture.tracker.costMicros(100, 20, 50);
            AiUsageStore.UsageRow row = usageRow(fixture);
            assertThat(row.calls()).isEqualTo(2);
            assertThat(row.failures()).isEqualTo(1);
            assertThat(row.inputTokens()).isEqualTo(100);
            assertThat(row.outputTokens()).isEqualTo(50);
            assertThat(row.costMicroUsd()).isEqualTo(estimate + actual);

            String summary = summaryLine(logs);
            assertThat(summary)
                    .contains("feature=needs_template")
                    .contains("outputTokens=50")
                    .contains("success=true")
                    .contains("hedged=true")
                    .doesNotContain(INPUT, "STUDENT", "OFFICE");
            assertThat(allLogs(logs)).doesNotContain(INPUT, "STUDENT", "OFFICE");
        }
    }

    @Test
    void visitorInterpretRequestIsHedgedWhenFirstAnswerIsSlow() {
        AtomicInteger calls = new AtomicInteger();
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                calls.incrementAndGet() == 1
                        ? AiTestSupport.FakeResponse.delayed(
                                AiTestSupport.chatResponse(OFFICE).body(), Duration.ofMillis(2_600), Duration.ZERO)
                        : AiTestSupport.chatResponse(STUDENT))) {
            HomePageController controller = new HomePageController(
                    mock(PublicCatalog.class),
                    fixture.needs,
                    mock(InsightRecorder.class),
                    fixture.catalog,
                    mock(CategoryPriceService.class),
                    new NeedsQueryService(fixture.catalog),
                    new UnmatchedCookieService(),
                    mock(MyQuestions.class));
            long started = System.nanoTime();
            ModelAndView mav = controller.interpret(
                    INPUT, new MockHttpServletRequest(), new MockHttpServletResponse());
            Duration elapsed = Duration.ofNanos(System.nanoTime() - started);

            String location = ((RedirectView) mav.getView()).getUrl();
            assertThat(location).startsWith("/recommends/ask?")
                    .contains("category=STUDENT")
                    .doesNotContain("OFFICE");
            assertThat(fixture.model.calls()).isEqualTo(2);
            assertThat(elapsed).isGreaterThanOrEqualTo(Duration.ofMillis(1_800));
            assertThat(elapsed).isLessThan(Duration.ofMillis(2_500));
        }
    }

    @Test
    void endsBothSlowRequestsWithinNineSeconds() {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                AiTestSupport.FakeResponse.delayed(
                        AiTestSupport.chatResponse(STUDENT).body(), Duration.ofSeconds(10), Duration.ZERO))) {
            ListAppender<ILoggingEvent> logs = captureAiClientLogs();
            long started = System.nanoTime();
            Optional<NeedsTemplateDraft> result;
            try {
                result = callTemplate(fixture, false);
            } finally {
                detachAiClientLogs(logs);
            }
            Duration elapsed = Duration.ofNanos(System.nanoTime() - started);

            assertThat(result).isEmpty();
            assertThat(fixture.model.calls()).isEqualTo(2);
            assertThat(elapsed).isGreaterThanOrEqualTo(Duration.ofMillis(8_800));
            assertThat(elapsed).isLessThan(Duration.ofMillis(10_500));
            AiUsageStore.UsageRow row = usageRow(fixture);
            long estimate = fixture.tracker.estimateMaxCostMicros();
            assertThat(row.calls()).isEqualTo(2);
            assertThat(row.failures()).isEqualTo(2);
            assertThat(row.outputTokens()).isZero();
            assertThat(row.costMicroUsd()).isEqualTo(estimate * 2);
            assertThat(summaryLine(logs))
                    .contains("success=false", "outputTokens=0", "hedged=true")
                    .doesNotContain(INPUT, "STUDENT");
        }
    }

    @Test
    void sendsOnlyOneRequestWhenFirstAnswerIsFast() {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                AiTestSupport.chatResponse(STUDENT))) {
            ListAppender<ILoggingEvent> logs = captureAiClientLogs();
            Optional<NeedsTemplateDraft> result;
            try {
                result = callTemplate(fixture, false);
            } finally {
                detachAiClientLogs(logs);
            }

            assertThat(result).isPresent();
            assertThat(result.get().category()).isEqualTo("STUDENT");
            assertThat(fixture.model.calls()).isEqualTo(1);
            AiUsageStore.UsageRow row = usageRow(fixture);
            assertThat(row.calls()).isEqualTo(1);
            assertThat(row.failures()).isZero();
            assertThat(row.inputTokens()).isEqualTo(100);
            assertThat(row.outputTokens()).isEqualTo(50);
            assertThat(row.costMicroUsd()).isEqualTo(fixture.tracker.costMicros(100, 20, 50));
            assertThat(summaryLine(logs))
                    .contains("success=true", "outputTokens=50", "hedged=false")
                    .doesNotContain(INPUT, "STUDENT");
        }
    }

    @Test
    void retriesImmediatelyOn429And500() {
        for (int status : List.of(429, 500)) {
            AtomicInteger calls = new AtomicInteger();
            try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                    calls.incrementAndGet() == 1
                            ? AiTestSupport.FakeResponse.status(status, "busy secret response")
                            : AiTestSupport.chatResponse(STUDENT))) {
                ListAppender<ILoggingEvent> logs = captureAiClientLogs();
                long started = System.nanoTime();
                Optional<NeedsTemplateDraft> result;
                try {
                    result = callTemplate(fixture, false);
                } finally {
                    detachAiClientLogs(logs);
                }
                Duration elapsed = Duration.ofNanos(System.nanoTime() - started);

                assertThat(result).as("status " + status).isPresent();
                assertThat(fixture.model.calls()).as("status " + status).isEqualTo(2);
                assertThat(elapsed).as("status " + status).isLessThan(Duration.ofMillis(1_900));
                AiUsageStore.UsageRow row = usageRow(fixture);
                assertThat(row.calls()).isEqualTo(2);
                assertThat(row.failures()).isEqualTo(1);
                assertThat(row.inputTokens()).isEqualTo(100);
                assertThat(row.outputTokens()).isEqualTo(50);
                assertThat(row.costMicroUsd()).isEqualTo(
                        fixture.tracker.estimateMaxCostMicros() + fixture.tracker.costMicros(100, 20, 50));
                assertThat(summaryLine(logs))
                        .contains("success=true", "hedged=true")
                        .doesNotContain(INPUT, "busy secret response");
            }
        }
    }

    @Test
    void doesNotRetryOn400() {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(request ->
                AiTestSupport.FakeResponse.status(400, "bad request secret response"))) {
            ListAppender<ILoggingEvent> logs = captureAiClientLogs();
            Optional<NeedsTemplateDraft> result;
            try {
                result = callTemplate(fixture, false);
            } finally {
                detachAiClientLogs(logs);
            }

            assertThat(result).isEmpty();
            assertThat(fixture.model.calls()).isEqualTo(1);
            AiUsageStore.UsageRow row = usageRow(fixture);
            assertThat(row.calls()).isEqualTo(1);
            assertThat(row.failures()).isEqualTo(1);
            assertThat(row.inputTokens()).isZero();
            assertThat(row.outputTokens()).isZero();
            assertThat(row.costMicroUsd()).isEqualTo(fixture.tracker.estimateMaxCostMicros());
            assertThat(summaryLine(logs))
                    .contains("success=false", "hedged=false")
                    .doesNotContain(INPUT, "bad request secret response");
            assertThat(allLogs(logs)).doesNotContain(INPUT, "bad request secret response");
        }
    }

    private static Optional<NeedsTemplateDraft> callTemplate(AiTestSupport.Fixture fixture, boolean rateLimit) {
        return fixture.client.callFor(
                NeedsTemplateDraft.class,
                AiFeature.NEEDS_TEMPLATE,
                "client",
                "system prompt",
                INPUT,
                "{}",
                fixture.props.effectiveTimeout(),
                rateLimit,
                800);
    }

    private static AiUsageStore.UsageRow usageRow(AiTestSupport.Fixture fixture) {
        var rows = fixture.store.usageByFeatureBetween(
                AiText.seoulToday(fixture.clock), AiText.seoulToday(fixture.clock));
        assertThat(rows).hasSize(1);
        return rows.get(0);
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

    private static String summaryLine(ListAppender<ILoggingEvent> appender) {
        List<String> lines = summaryLines(appender);
        assertThat(lines).hasSize(1);
        return lines.get(0);
    }

    private static String allLogs(ListAppender<ILoggingEvent> appender) {
        return appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .collect(Collectors.joining("\n"));
    }
}
