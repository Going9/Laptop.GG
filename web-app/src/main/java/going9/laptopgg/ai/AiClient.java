package going9.laptopgg.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class AiClient implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(AiClient.class);
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final URI DEFAULT_ENDPOINT = URI.create("https://api.openai.com/v1/chat/completions");
    private static final Duration HEDGE_DELAY = Duration.ofSeconds(2);
    private static final Duration HEDGE_TOTAL_TIMEOUT = Duration.ofSeconds(6);

    private final AiProperties properties;
    private final AiCallLimiter limiter;
    private final AiUsageTracker usageTracker;
    private final String apiKey;
    private final URI endpoint;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public AiClient(AiProperties properties, AiCallLimiter limiter, AiUsageTracker usageTracker, String apiKey) {
        this(properties, limiter, usageTracker, apiKey, DEFAULT_ENDPOINT);
    }

    AiClient(AiProperties properties, AiCallLimiter limiter, AiUsageTracker usageTracker, String apiKey, URI endpoint) {
        this.properties = properties;
        this.limiter = limiter;
        this.usageTracker = usageTracker;
        this.apiKey = apiKey;
        this.endpoint = endpoint;
    }

    public Optional<AiNeedsDraft> call(
            AiFeature feature,
            String clientKey,
            String systemPrompt,
            String userMessage,
            String jsonSchema
    ) {
        return callFor(
                AiNeedsDraft.class, feature, clientKey, systemPrompt, userMessage, jsonSchema,
                properties.effectiveTimeout(), true, properties.effectiveMaxCompletionTokens());
    }

    Optional<AiNeedsDraft> call(
            AiFeature feature,
            String clientKey,
            String systemPrompt,
            String userMessage,
            String jsonSchema,
            Duration timeout,
            boolean applyRateLimit
    ) {
        return callFor(
                AiNeedsDraft.class, feature, clientKey, systemPrompt, userMessage, jsonSchema,
                timeout, applyRateLimit, properties.effectiveMaxCompletionTokens());
    }

    <T> Optional<T> callWithoutRateLimit(
            Class<T> responseType,
            AiFeature feature,
            String clientKey,
            String systemPrompt,
            String userMessage,
            String jsonSchema
    ) {
        return callWithoutRateLimit(
                responseType, feature, clientKey, systemPrompt, userMessage, jsonSchema,
                properties.effectiveMaxCompletionTokens());
    }

    <T> Optional<T> callWithoutRateLimit(
            Class<T> responseType,
            AiFeature feature,
            String clientKey,
            String systemPrompt,
            String userMessage,
            String jsonSchema,
            int maxCompletionTokens
    ) {
        return callFor(
                responseType, feature, clientKey, systemPrompt, userMessage, jsonSchema,
                properties.effectiveTimeout(), false, maxCompletionTokens);
    }

    <T> Optional<T> callFor(
            Class<T> responseType,
            AiFeature feature,
            String clientKey,
            String systemPrompt,
            String userMessage,
            String jsonSchema,
            Duration timeout,
            boolean applyRateLimit,
            int maxCompletionTokens
    ) {
        long startedNanos = System.nanoTime();
        CallSummary summary = new CallSummary();
        try {
            Optional<T> result = feature == AiFeature.NEEDS_TEMPLATE
                    ? callHedged(responseType, feature, clientKey, systemPrompt, userMessage, jsonSchema,
                            applyRateLimit, maxCompletionTokens, summary)
                    : callInternal(
                            responseType, feature, clientKey, systemPrompt, userMessage, jsonSchema,
                            timeout, applyRateLimit, maxCompletionTokens, summary);
            summary.success = result.isPresent();
            return result;
        } finally {
            long elapsedMs = (System.nanoTime() - startedNanos) / 1_000_000L;
            log.info("AI call: feature={} durationMs={} outputTokens={} success={} hedged={}",
                    feature.key(), elapsedMs, summary.outputTokens, summary.success, summary.hedged);
        }
    }

    private <T> Optional<T> callHedged(
            Class<T> responseType,
            AiFeature feature,
            String clientKey,
            String systemPrompt,
            String userMessage,
            String jsonSchema,
            boolean applyRateLimit,
            int maxCompletionTokens,
            CallSummary summary
    ) {
        if (!properties.isEnabled()) {
            return Optional.empty();
        }
        if (apiKey == null || apiKey.isBlank()) {
            return Optional.empty();
        }
        String requestBody;
        try {
            requestBody = requestBody(systemPrompt, userMessage, jsonSchema, maxCompletionTokens);
        } catch (RuntimeException ex) {
            log.warn("AI call fallback: {}", ex.getClass().getSimpleName());
            return Optional.empty();
        }
        long deadline = System.nanoTime() + HEDGE_TOTAL_TIMEOUT.toNanos();
        AiUsageTracker.Reservation firstReservation = reserve(feature);
        if (firstReservation == null) {
            return Optional.empty();
        }
        if (applyRateLimit && !limiter.tryAcquire(clientKey)) {
            usageTracker.release(firstReservation);
            return Optional.empty();
        }
        Attempt<T> first = launch(firstReservation, requestBody);
        if (first == null) {
            return Optional.empty();
        }
        List<Attempt<T>> attempts = new ArrayList<>(2);
        attempts.add(first);
        long hedgeAt = System.nanoTime() + HEDGE_DELAY.toNanos();
        boolean hedgeLaunched = false;

        while (true) {
            for (Attempt<T> attempt : attempts) {
                if (attempt.processed || !attempt.signal.isDone()) {
                    continue;
                }
                AttemptOutcome<T> outcome = processAttempt(attempt, attempt.signal.join(), responseType);
                summary.outputTokens = outcome.outputTokens();
                if (outcome.success()) {
                    cancelOthers(attempts, attempt, responseType);
                    return Optional.of(outcome.value());
                }
            }

            if (!hedgeLaunched) {
                if (first.processed) {
                    if (!first.outcome.retryable()) {
                        return Optional.empty();
                    }
                    Attempt<T> second = launchNext(feature, requestBody);
                    hedgeLaunched = true;
                    if (second == null) {
                        return Optional.empty();
                    }
                    attempts.add(second);
                    summary.hedged = true;
                } else if (System.nanoTime() >= hedgeAt) {
                    Attempt<T> second = launchNext(feature, requestBody);
                    hedgeLaunched = true;
                    if (second != null) {
                        attempts.add(second);
                        summary.hedged = true;
                    }
                }
            }

            List<Attempt<T>> active = new ArrayList<>();
            for (Attempt<T> attempt : attempts) {
                if (!attempt.processed) {
                    active.add(attempt);
                }
            }
            if (active.isEmpty()) {
                return Optional.empty();
            }
            long now = System.nanoTime();
            if (now >= deadline) {
                cancelAll(attempts, responseType, "TimeoutException");
                return Optional.empty();
            }
            long waitUntil = hedgeLaunched ? deadline : Math.min(deadline, hedgeAt);
            if (waitForSignal(active, waitUntil)) {
                cancelAll(attempts, responseType, "InterruptedException");
                Thread.currentThread().interrupt();
                return Optional.empty();
            }
        }
    }

    private AiUsageTracker.Reservation reserve(AiFeature feature) {
        try {
            return usageTracker.reserve(feature, properties.effectiveModel());
        } catch (RuntimeException ex) {
            log.warn("AI call fallback: {}", ex.getClass().getSimpleName());
            return null;
        }
    }

    private <T> Attempt<T> launchNext(AiFeature feature, String requestBody) {
        AiUsageTracker.Reservation reservation = reserve(feature);
        return reservation == null ? null : launch(reservation, requestBody);
    }

    private <T> Attempt<T> launch(AiUsageTracker.Reservation reservation, String requestBody) {
        try {
            HttpRequest request = HttpRequest.newBuilder(endpoint)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                    .build();
            CompletableFuture<HttpResponse<String>> future =
                    httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new Attempt<>(reservation, future, future.handle(
                    (response, error) -> new HttpResult(response, error)));
        } catch (RuntimeException ex) {
            usageTracker.complete(reservation, false, null);
            log.warn("AI call fallback: {}", ex.getClass().getSimpleName());
            return null;
        }
    }

    private <T> AttemptOutcome<T> processAttempt(
            Attempt<T> attempt, HttpResult result, Class<T> responseType) {
        if (attempt.processed) {
            return attempt.outcome;
        }
        attempt.processed = true;
        if (result.error() != null) {
            Throwable cause = result.error() instanceof CompletionException && result.error().getCause() != null
                    ? result.error().getCause() : result.error();
            usageTracker.complete(attempt.reservation, false, null);
            log.warn("AI call fallback: {}", cause.getClass().getSimpleName());
            attempt.outcome = AttemptOutcome.failure(!(cause instanceof CancellationException));
            return attempt.outcome;
        }
        HttpResponse<String> response = result.response();
        if (response.statusCode() != 200) {
            usageTracker.complete(attempt.reservation, false, null);
            log.warn("AI call fallback: HTTP {}", response.statusCode());
            int status = response.statusCode();
            boolean retryable = status < 400 || status >= 500 || status == 429;
            attempt.outcome = AttemptOutcome.failure(retryable);
            return attempt.outcome;
        }
        JsonNode root;
        try {
            root = MAPPER.readTree(response.body());
            if (root == null) {
                throw new IllegalStateException("empty response body");
            }
        } catch (RuntimeException ex) {
            usageTracker.complete(attempt.reservation, false, null);
            log.warn("AI call fallback: {}", ex.getClass().getSimpleName());
            attempt.outcome = AttemptOutcome.failure(false);
            return attempt.outcome;
        }
        AiUsageTracker.Usage usage = usageOf(root);
        try {
            T parsed = parseDraft(root, responseType);
            usageTracker.complete(attempt.reservation, true, usage);
            attempt.outcome = new AttemptOutcome<>(true, parsed, false,
                    usage == null ? 0 : usage.outputTokens());
        } catch (RuntimeException ex) {
            usageTracker.complete(attempt.reservation, false, usage);
            log.warn("AI call fallback: {}", ex.getClass().getSimpleName());
            attempt.outcome = new AttemptOutcome<>(false, null, false,
                    usage == null ? 0 : usage.outputTokens());
        }
        return attempt.outcome;
    }

    private <T> void cancelOthers(List<Attempt<T>> attempts, Attempt<T> winner, Class<T> responseType) {
        for (Attempt<T> attempt : attempts) {
            if (attempt == winner || attempt.processed) {
                continue;
            }
            if (attempt.future.cancel(true)) {
                attempt.processed = true;
                usageTracker.complete(attempt.reservation, false, null);
                log.warn("AI call fallback: CancellationException");
                attempt.outcome = AttemptOutcome.failure(false);
            } else {
                processAttempt(attempt, attempt.signal.join(), responseType);
            }
        }
    }

    private <T> void cancelAll(List<Attempt<T>> attempts, Class<T> responseType, String reason) {
        for (Attempt<T> attempt : attempts) {
            if (attempt.processed) {
                continue;
            }
            if (attempt.future.cancel(true)) {
                attempt.processed = true;
                usageTracker.complete(attempt.reservation, false, null);
                log.warn("AI call fallback: {}", reason);
                attempt.outcome = AttemptOutcome.failure(false);
            } else {
                processAttempt(attempt, attempt.signal.join(), responseType);
            }
        }
    }

    private static boolean waitForSignal(List<? extends Attempt<?>> active, long waitUntilNanos) {
        long remaining = waitUntilNanos - System.nanoTime();
        if (remaining <= 0) {
            return false;
        }
        CompletableFuture<?>[] signals = active.stream()
                .map(attempt -> attempt.signal)
                .toArray(CompletableFuture[]::new);
        try {
            CompletableFuture.anyOf(signals).get(remaining, TimeUnit.NANOSECONDS);
            return false;
        } catch (TimeoutException ex) {
            return false;
        } catch (InterruptedException ex) {
            return true;
        } catch (ExecutionException ex) {
            return false;
        }
    }

    boolean isWarmupConfigured() {
        return properties.isEnabled() && apiKey != null && !apiKey.isBlank();
    }

    private <T> Optional<T> callInternal(
            Class<T> responseType,
            AiFeature feature,
            String clientKey,
            String systemPrompt,
            String userMessage,
            String jsonSchema,
            Duration timeout,
            boolean applyRateLimit,
            int maxCompletionTokens,
            CallSummary summary
    ) {
        if (!properties.isEnabled()) {
            return Optional.empty();
        }
        if (apiKey == null || apiKey.isBlank()) {
            return Optional.empty();
        }

        AiUsageTracker.Reservation reservation;
        try {
            reservation = usageTracker.reserve(feature, properties.effectiveModel());
        } catch (RuntimeException ex) {
            log.warn("AI call fallback: {}", ex.getClass().getSimpleName());
            return Optional.empty();
        }
        if (reservation == null) {
            return Optional.empty();
        }
        if (applyRateLimit && !limiter.tryAcquire(clientKey)) {
            usageTracker.release(reservation);
            return Optional.empty();
        }

        HttpResponse<String> response;
        CompletableFuture<HttpResponse<String>> future = null;
        try {
            HttpRequest request = HttpRequest.newBuilder(endpoint)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            requestBody(systemPrompt, userMessage, jsonSchema, maxCompletionTokens),
                            StandardCharsets.UTF_8))
                    .build();
            future = httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            response = future.get(timeout.toNanos(), TimeUnit.NANOSECONDS);
        } catch (TimeoutException ex) {
            cancel(future);
            usageTracker.complete(reservation, false, null);
            log.warn("AI call fallback: {}", ex.getClass().getSimpleName());
            return Optional.empty();
        } catch (InterruptedException ex) {
            cancel(future);
            Thread.currentThread().interrupt();
            usageTracker.complete(reservation, false, null);
            log.warn("AI call fallback: {}", ex.getClass().getSimpleName());
            return Optional.empty();
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause() == null ? ex : ex.getCause();
            usageTracker.complete(reservation, false, null);
            log.warn("AI call fallback: {}", cause.getClass().getSimpleName());
            return Optional.empty();
        } catch (RuntimeException ex) {
            cancel(future);
            usageTracker.complete(reservation, false, null);
            log.warn("AI call fallback: {}", ex.getClass().getSimpleName());
            return Optional.empty();
        }

        if (response.statusCode() != 200) {
            usageTracker.complete(reservation, false, null);
            log.warn("AI call fallback: HTTP {}", response.statusCode());
            return Optional.empty();
        }

        JsonNode root;
        try {
            root = MAPPER.readTree(response.body());
            if (root == null) {
                throw new IllegalStateException("empty response body");
            }
        } catch (RuntimeException ex) {
            usageTracker.complete(reservation, false, null);
            log.warn("AI call fallback: {}", ex.getClass().getSimpleName());
            return Optional.empty();
        }

        AiUsageTracker.Usage usage = usageOf(root);
        summary.outputTokens = usage == null ? 0 : usage.outputTokens();
        try {
            T parsed = parseDraft(root, responseType);
            usageTracker.complete(reservation, true, usage);
            return Optional.of(parsed);
        } catch (RuntimeException ex) {
            usageTracker.complete(reservation, false, usage);
            log.warn("AI call fallback: {}", ex.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private static void cancel(CompletableFuture<?> future) {
        if (future != null) {
            future.cancel(true);
        }
    }

    private String requestBody(
            String systemPrompt, String userMessage, String jsonSchema, int maxCompletionTokens) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userMessage)));
        body.put("model", properties.effectiveModel());
        body.put("max_completion_tokens", maxCompletionTokens);
        body.put("reasoning_effort", properties.effectiveReasoningEffort());
        body.put("response_format", Map.of(
                "type", "json_schema",
                "json_schema", Map.of(
                        "name", "json_schema",
                        "strict", true,
                        "schema", MAPPER.readValue(jsonSchema, Map.class))));
        body.put("store", false);
        return MAPPER.writeValueAsString(body);
    }

    private static <T> T parseDraft(JsonNode root, Class<T> responseType) {
        JsonNode choices = root.get("choices");
        if (choices == null || !choices.isArray() || choices.isEmpty()) {
            throw new IllegalStateException("no choices");
        }
        JsonNode choice = choices.get(0);
        JsonNode message = choice.get("message");
        if (message == null || !message.isObject()) {
            throw new IllegalStateException("no message");
        }
        JsonNode refusal = message.get("refusal");
        if (refusal != null && !refusal.isNull() && !refusal.asString("").isBlank()) {
            throw new IllegalStateException("refusal");
        }
        JsonNode finishReason = choice.get("finish_reason");
        if (finishReason != null && !finishReason.isNull()
                && !"stop".equals(finishReason.asString(""))) {
            throw new IllegalStateException("truncated response");
        }
        JsonNode contentNode = message.get("content");
        if (contentNode == null || !contentNode.isString()) {
            throw new IllegalStateException("empty content");
        }
        String content = contentNode.asString();
        if (content == null || content.isBlank()) {
            throw new IllegalStateException("empty content");
        }
        T parsed = MAPPER.readValue(content, responseType);
        if (parsed == null) {
            throw new IllegalStateException("empty draft");
        }
        return parsed;
    }

    private static AiUsageTracker.Usage usageOf(JsonNode root) {
        JsonNode usage = root.get("usage");
        if (usage == null || !usage.isObject()) {
            return null;
        }
        long input = tokenCount(usage.get("prompt_tokens"));
        long output = tokenCount(usage.get("completion_tokens"));
        long cached = 0;
        JsonNode details = usage.get("prompt_tokens_details");
        if (details != null && details.isObject()) {
            cached = tokenCount(details.get("cached_tokens"));
        }
        return new AiUsageTracker.Usage(input, cached, output);
    }

    private static long tokenCount(JsonNode node) {
        if (node == null || !node.isNumber()) {
            return 0;
        }
        return Math.max(0, node.asLong());
    }

    @Override
    public void close() {
        httpClient.shutdownNow();
    }

    private static final class CallSummary {
        long outputTokens;
        boolean success;
        boolean hedged;
    }

    private record HttpResult(HttpResponse<String> response, Throwable error) {
    }

    private record AttemptOutcome<T>(boolean success, T value, boolean retryable, long outputTokens) {
        static <T> AttemptOutcome<T> failure(boolean retryable) {
            return new AttemptOutcome<>(false, null, retryable, 0);
        }
    }

    private static final class Attempt<T> {
        final AiUsageTracker.Reservation reservation;
        final CompletableFuture<HttpResponse<String>> future;
        final CompletableFuture<HttpResult> signal;
        boolean processed;
        AttemptOutcome<T> outcome;

        Attempt(
                AiUsageTracker.Reservation reservation,
                CompletableFuture<HttpResponse<String>> future,
                CompletableFuture<HttpResult> signal
        ) {
            this.reservation = reservation;
            this.future = future;
            this.signal = signal;
        }
    }
}
