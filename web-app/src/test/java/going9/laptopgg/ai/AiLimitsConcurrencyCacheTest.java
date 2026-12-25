package going9.laptopgg.ai;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class AiLimitsConcurrencyCacheTest {

    @Test
    void cacheUsesLinkedHashMapLruLimitAndOneHourTtl() {
        AiTestSupport.MutableClock clock = new AiTestSupport.MutableClock(Instant.parse("2026-12-25T00:00:00Z"));
        InterpretationCache<String> cache = new InterpretationCache<>(clock);
        for (int i = 0; i < 500; i++) {
            cache.put("key-" + i, "value-" + i);
        }
        assertThat(cache.get("key-0")).isEqualTo("value-0");
        cache.put("key-500", "value-500");
        assertThat(cache.get("key-0")).isEqualTo("value-0");
        assertThat(cache.get("key-1")).isNull();
        assertThat(cache.get("key-500")).isEqualTo("value-500");

        clock.advance(Duration.ofMinutes(59));
        assertThat(cache.get("key-0")).isEqualTo("value-0");
        clock.advance(Duration.ofMinutes(1));
        assertThat(cache.get("key-0")).isNull();
    }

    @Test
    void sameInputIsCachedForOneHourAndNormalizationHitsCache() {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(prompt ->
                AiTestSupport.chatResponse(AiTestSupport.emptyNeedsJson()))) {
            String input = "예산 120만원 대학생";
            InterpretedNeeds first = fixture.needs.interpret(input, "client");
            InterpretedNeeds second = fixture.needs.interpret("  " + input + "  ", "client");

            assertThat(first.source()).isEqualTo(Source.AI);
            assertThat(second.source()).isEqualTo(Source.AI);
            assertThat(second.budgetWon()).isEqualTo(1_200_000);
            assertThat(fixture.model.calls()).isEqualTo(1);

            fixture.needs.interpret("예산 130만원 대학생", "client");
            assertThat(fixture.model.calls()).isEqualTo(2);

            fixture.clock.advance(Duration.ofHours(1));
            fixture.needs.interpret(input, "client");
            assertThat(fixture.model.calls()).isEqualTo(3);
        }
    }

    @Test
    void concurrentSameInputCallsModelOnlyOnce() throws Exception {
        CountDownLatch modelStarted = new CountDownLatch(1);
        CountDownLatch releaseModel = new CountDownLatch(1);
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(prompt -> {
            modelStarted.countDown();
            try {
                releaseModel.await(1, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            return AiTestSupport.chatResponse(AiTestSupport.emptyNeedsJson());
        })) {
            ExecutorService pool = Executors.newFixedThreadPool(6);
            try {
                List<Future<InterpretedNeeds>> futures = new ArrayList<>();
                CountDownLatch start = new CountDownLatch(1);
                for (int i = 0; i < 6; i++) {
                    int index = i;
                    futures.add(pool.submit(() -> {
                        start.await(1, TimeUnit.SECONDS);
                        return fixture.needs.interpret("예산 120만원 대학생 같은 입력", "client-" + index);
                    }));
                }
                start.countDown();
                assertThat(modelStarted.await(1, TimeUnit.SECONDS)).isTrue();
                Thread.sleep(80);
                releaseModel.countDown();

                for (Future<InterpretedNeeds> future : futures) {
                    InterpretedNeeds result = future.get(1, TimeUnit.SECONDS);
                    assertThat(result.source()).isEqualTo(Source.AI);
                    assertThat(result.budgetWon()).isEqualTo(1_200_000);
                }
                assertThat(fixture.model.calls()).isEqualTo(1);
            } finally {
                releaseModel.countDown();
                pool.shutdownNow();
            }
        }
    }

    @Test
    void clientAndGlobalRateLimitsUseSlidingWindowsAndPruneOldEntries() {
        AiTestSupport.MutableClock clock = new AiTestSupport.MutableClock(Instant.parse("2026-12-25T00:00:00Z"));
        AiCallLimiter limiter = new AiCallLimiter(clock);
        for (int i = 0; i < 10; i++) {
            assertThat(limiter.tryAcquire("client-a")).isTrue();
        }
        assertThat(limiter.tryAcquire("client-a")).isFalse();
        assertThat(limiter.tryAcquire("client-b")).isTrue();

        clock.advance(Duration.ofMinutes(10).plusMillis(1));
        assertThat(limiter.tryAcquire("client-a")).isTrue();

        AiCallLimiter globalLimiter = new AiCallLimiter(clock);
        for (int i = 0; i < 30; i++) {
            assertThat(globalLimiter.tryAcquire("client-" + i)).isTrue();
        }
        assertThat(globalLimiter.tryAcquire("client-31")).isFalse();
        clock.advance(Duration.ofMinutes(1).plusMillis(1));
        assertThat(globalLimiter.tryAcquire("client-31")).isTrue();
    }

    @Test
    void interpreterStopsAfterTenCallsPerClientKey() {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(prompt ->
                AiTestSupport.chatResponse(AiTestSupport.emptyNeedsJson()))) {
            for (int i = 0; i < 10; i++) {
                assertThat(fixture.needs.interpret("예산 120만원 대학생 " + i, "client").source())
                        .isEqualTo(Source.AI);
            }
            InterpretedNeeds eleventh = fixture.needs.interpret("예산 120만원 대학생 11", "client");

            assertThat(eleventh.source()).isEqualTo(Source.RULES);
            assertThat(fixture.model.calls()).isEqualTo(10);
            List<AiUsageStore.UsageRow> rows = fixture.store.usageByFeatureForDate(
                    AiText.seoulToday(fixture.clock));
            assertThat(rows).hasSize(1);
            assertThat(rows.get(0).calls()).isEqualTo(10);
        }
    }

    @Test
    void dailyLimitExceededSkipsModelCall() {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(prompt ->
                AiTestSupport.chatResponse(AiTestSupport.emptyNeedsJson()))) {
            fixture.props.setDailyLimitUsd(0.0002);

            InterpretedNeeds result = fixture.needs.interpret("예산 120만원 대학생", "client");

            assertThat(result.source()).isEqualTo(Source.RULES);
            assertThat(result.budgetWon()).isEqualTo(1_200_000);
            assertThat(fixture.model.calls()).isZero();
            assertThat(fixture.store.usageByFeatureForDate(AiText.seoulToday(fixture.clock))).isEmpty();
        }
    }

    @Test
    void seededDailyAndMonthlyUsageBlocksCalls() {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(prompt ->
                AiTestSupport.chatResponse(AiTestSupport.emptyNeedsJson()))) {
            fixture.store.addUsage(AiText.seoulToday(fixture.clock), "needs", "gpt-6-luna",
                    1, 0, 0, 0, 0, fixture.props.dailyLimitMicros());

            InterpretedNeeds dailyBlocked = fixture.needs.interpret("예산 120만원", "client");
            assertThat(dailyBlocked.source()).isEqualTo(Source.RULES);
            assertThat(fixture.model.calls()).isZero();

            try (AiTestSupport.Fixture monthly = AiTestSupport.Fixture.fake(prompt ->
                    AiTestSupport.chatResponse(AiTestSupport.emptyNeedsJson()))) {
                monthly.store.addUsage(AiText.seoulToday(monthly.clock).withDayOfMonth(1),
                        "needs", "gpt-6-luna", 1, 0, 0, 0, 0, monthly.props.monthlyLimitMicros());
                InterpretedNeeds monthlyBlocked = monthly.needs.interpret("예산 120만원", "client");
                assertThat(monthlyBlocked.source()).isEqualTo(Source.RULES);
                assertThat(monthly.model.calls()).isZero();
            }
        }
    }

    @Test
    void concurrentCallsCannotTogetherExceedDailyLimit() throws Exception {
        CountDownLatch modelStarted = new CountDownLatch(1);
        CountDownLatch releaseModel = new CountDownLatch(1);
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(prompt -> {
            modelStarted.countDown();
            try {
                releaseModel.await(1, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            return AiTestSupport.chatResponse(AiTestSupport.emptyNeedsJson());
        })) {
            fixture.props.setDailyLimitUsd(0.0005);
            ExecutorService pool = Executors.newFixedThreadPool(4);
            try {
                CountDownLatch start = new CountDownLatch(1);
                CountDownLatch rejected = new CountDownLatch(3);
                List<Future<InterpretedNeeds>> futures = new ArrayList<>();
                for (int i = 0; i < 4; i++) {
                    int index = i;
                    futures.add(pool.submit((Callable<InterpretedNeeds>) () -> {
                        start.await(1, TimeUnit.SECONDS);
                        InterpretedNeeds result = fixture.needs.interpret("예산 120만원 롤 " + index, "client-" + index);
                        if (result.source() == Source.RULES) {
                            rejected.countDown();
                        }
                        return result;
                    }));
                }
                start.countDown();
                assertThat(modelStarted.await(1, TimeUnit.SECONDS)).isTrue();
                assertThat(rejected.await(1, TimeUnit.SECONDS)).isTrue();
                releaseModel.countDown();

                int aiCount = 0;
                int ruleCount = 0;
                for (Future<InterpretedNeeds> future : futures) {
                    InterpretedNeeds result = future.get(1, TimeUnit.SECONDS);
                    if (result.source() == Source.AI) {
                        aiCount++;
                    } else {
                        ruleCount++;
                    }
                }
                assertThat(aiCount).isEqualTo(1);
                assertThat(ruleCount).isEqualTo(3);
                assertThat(fixture.model.calls()).isEqualTo(1);
                List<AiUsageStore.UsageRow> rows = fixture.store.usageByFeatureForDate(
                        AiText.seoulToday(fixture.clock));
                assertThat(rows).hasSize(1);
                assertThat(rows.get(0).calls()).isEqualTo(1);
            } finally {
                releaseModel.countDown();
                pool.shutdownNow();
            }
        }
    }

    @Test
    void usageReportSummarizesAsiaSeoulTodayAndMonthWithLimits() {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(prompt ->
                AiTestSupport.chatResponse(AiTestSupport.emptyNeedsJson(), 100, 20, 50))) {
            fixture.clock.setInstant(Instant.parse("2026-12-25T16:30:00Z"));
            fixture.needs.interpret("예산 120만원 대학생", "client");
            fixture.store.addUsage(java.time.LocalDate.of(2026, 12, 5), "needs", "gpt-6-luna",
                    2, 1, 200, 0, 100, 5_000);
            fixture.store.addUsage(java.time.LocalDate.of(2026, 11, 30), "product", "gpt-6-luna",
                    9, 0, 900, 0, 900, 9_000);

            AiUsageReport.Summary summary = fixture.report.summary();

            assertThat(summary.today()).isEqualTo(java.time.LocalDate.of(2026, 12, 26));
            assertThat(summary.monthStart()).isEqualTo(java.time.LocalDate.of(2026, 12, 1));
            assertThat(summary.monthEnd()).isEqualTo(java.time.LocalDate.of(2026, 12, 31));
            assertThat(summary.todayByFeature()).hasSize(1);
            AiUsageReport.FeatureUsage today = summary.todayByFeature().get(0);
            assertThat(today.feature()).isEqualTo("needs");
            assertThat(today.calls()).isEqualTo(1);
            assertThat(today.failures()).isZero();
            assertThat(today.inputTokens()).isEqualTo(100);
            assertThat(today.cachedInputTokens()).isEqualTo(20);
            assertThat(today.outputTokens()).isEqualTo(50);
            assertThat(today.costMicroUsd()).isEqualTo(33);
            assertThat(today.totalTokens()).isEqualTo(150);

            assertThat(summary.monthByFeature()).hasSize(1);
            AiUsageReport.FeatureUsage month = summary.monthByFeature().get(0);
            assertThat(month.calls()).isEqualTo(3);
            assertThat(month.failures()).isEqualTo(1);
            assertThat(month.inputTokens()).isEqualTo(300);
            assertThat(month.cachedInputTokens()).isEqualTo(20);
            assertThat(month.outputTokens()).isEqualTo(150);
            assertThat(month.costMicroUsd()).isEqualTo(5_033);
            assertThat(summary.todayCostMicroUsd()).isEqualTo(33);
            assertThat(summary.monthCostMicroUsd()).isEqualTo(5_033);
            assertThat(summary.limits().dailyLimitUsd()).isEqualTo(1.0);
            assertThat(summary.limits().monthlyLimitUsd()).isEqualTo(10.0);
            assertThat(summary.limits().dailyLimitMicroUsd()).isEqualTo(1_000_000);
            assertThat(summary.limits().monthlyLimitMicroUsd()).isEqualTo(10_000_000);
        }
    }

    @Test
    void productAndNeedsHaveSeparateFeatureRows() {
        try (AiTestSupport.Fixture fixture = AiTestSupport.Fixture.fake(prompt ->
                AiTestSupport.chatResponse(AiTestSupport.emptyNeedsJson()))) {
            fixture.needs.interpret("예산 120만원 대학생", "client-a");
            fixture.store.addUsage(AiText.seoulToday(fixture.clock), "product", "gpt-6-luna",
                    1, 0, 10, 0, 5, 2);
            AiUsageReport.Summary summary = fixture.report.summary();
            assertThat(summary.todayByFeature()).extracting(AiUsageReport.FeatureUsage::feature)
                    .containsExactly("needs", "product");
        }
    }

    @Test
    void maxInputEstimateUsesTwoThousandTokensAndUsageWriteFailureKeepsReservation() {
        AiTestSupport.MutableClock clock = new AiTestSupport.MutableClock(
                Instant.parse("2026-12-25T00:00:00Z"));
        AiProperties props = new AiProperties();
        props.setDailyLimitUsd(0.0005);
        AiUsageStore store = org.mockito.Mockito.mock(AiUsageStore.class);
        org.mockito.Mockito.when(store.totalCostMicros(org.mockito.ArgumentMatchers.any())).thenReturn(0L);
        org.mockito.Mockito.when(store.totalCostMicrosBetween(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any())).thenReturn(0L);
        org.mockito.Mockito.doThrow(new RuntimeException("database down"))
                .when(store).addUsage(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                        org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyLong(),
                        org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong(),
                        org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong(),
                        org.mockito.ArgumentMatchers.anyLong());
        AiUsageTracker tracker = new AiUsageTracker(store, props, clock);

        assertThat(tracker.estimateMaxCostMicros()).isEqualTo(400L);
        AiUsageTracker.Reservation first = tracker.reserve(AiFeature.NEEDS, "gpt-6-luna");
        assertThat(first).isNotNull();
        tracker.complete(first, true, null);
        assertThat(tracker.reserve(AiFeature.NEEDS, "gpt-6-luna")).isNull();
    }
}
