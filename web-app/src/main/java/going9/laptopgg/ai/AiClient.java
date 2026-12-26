package going9.laptopgg.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

public class AiClient implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(AiClient.class);

    private final AiProperties properties;
    private final AiCallLimiter limiter;
    private final AiUsageTracker usageTracker;
    private final Supplier<ChatModel> chatModelSupplier;
    private final String apiKey;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public AiClient(
            AiProperties properties,
            AiCallLimiter limiter,
            AiUsageTracker usageTracker,
            java.time.Clock clock,
            Supplier<ChatModel> chatModelSupplier,
            String apiKey
    ) {
        this.properties = properties;
        this.limiter = limiter;
        this.usageTracker = usageTracker;
        this.chatModelSupplier = chatModelSupplier;
        this.apiKey = apiKey;
    }

    public <T> Optional<T> call(
            AiFeature feature,
            String clientKey,
            String systemPrompt,
            String userMessage,
            String jsonSchema,
            BeanOutputConverter<T> converter
    ) {
        return call(
                feature, clientKey, systemPrompt, userMessage, jsonSchema, converter,
                properties.effectiveTimeout(), true);
    }

    <T> Optional<T> call(
            AiFeature feature,
            String clientKey,
            String systemPrompt,
            String userMessage,
            String jsonSchema,
            BeanOutputConverter<T> converter,
            Duration timeout,
            boolean applyRateLimit
    ) {
        long startedNanos = System.nanoTime();
        CallSummary summary = new CallSummary();
        try {
            Optional<T> result = callInternal(
                    feature, clientKey, systemPrompt, userMessage, jsonSchema, converter,
                    timeout, applyRateLimit, summary);
            summary.success = result.isPresent();
            return result;
        } finally {
            long elapsedMs = (System.nanoTime() - startedNanos) / 1_000_000L;
            log.info("AI call: feature={} durationMs={} outputTokens={} success={}",
                    feature.key(), elapsedMs, summary.outputTokens, summary.success);
        }
    }

    boolean isWarmupConfigured() {
        return properties.isEnabled() && apiKey != null && !apiKey.isBlank();
    }

    private <T> Optional<T> callInternal(
            AiFeature feature,
            String clientKey,
            String systemPrompt,
            String userMessage,
            String jsonSchema,
            BeanOutputConverter<T> converter,
            Duration timeout,
            boolean applyRateLimit,
            CallSummary summary
    ) {
        if (!properties.isEnabled()) {
            log.debug("AI call fallback: {}", FailureKind.DISABLED.name());
            return Optional.empty();
        }
        if (apiKey == null || apiKey.isBlank()) {
            log.debug("AI call fallback: {}", FailureKind.NO_KEY.name());
            return Optional.empty();
        }
        ChatModel chatModel = chatModelSupplier.get();
        if (chatModel == null) {
            log.debug("AI call fallback: {}", FailureKind.NO_MODEL.name());
            return Optional.empty();
        }

        AiUsageTracker.Reservation reservation;
        try {
            reservation = usageTracker.reserve(feature, properties.effectiveModel());
        } catch (RuntimeException ex) {
            log.warn("AI call fallback: {}", FailureKind.USAGE_ERROR.name());
            return Optional.empty();
        }
        if (reservation == null) {
            log.warn("AI call fallback: {}", FailureKind.BUDGET_LIMIT.name());
            return Optional.empty();
        }
        if (applyRateLimit && !limiter.tryAcquire(clientKey)) {
            usageTracker.release(reservation);
            log.warn("AI call fallback: {}", FailureKind.RATE_LIMIT.name());
            return Optional.empty();
        }

        Prompt prompt = buildPrompt(systemPrompt, userMessage, jsonSchema, timeout);
        ChatResponse response;
        try {
            response = invokeWithTimeout(chatModel, prompt, timeout);
        } catch (TimeoutException ex) {
            usageTracker.complete(reservation, false, null);
            log.warn("AI call fallback: {}", FailureKind.TIMEOUT.name());
            return Optional.empty();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            usageTracker.complete(reservation, false, null);
            log.warn("AI call fallback: {}", FailureKind.TIMEOUT.name());
            return Optional.empty();
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause() == null ? ex : ex.getCause();
            usageTracker.complete(reservation, false, null);
            log.warn("AI call fallback: {}", classify(cause).name());
            return Optional.empty();
        } catch (RuntimeException ex) {
            usageTracker.complete(reservation, false, null);
            log.warn("AI call fallback: {}", classify(ex).name());
            return Optional.empty();
        }

        Usage usage = usageOf(response);
        summary.outputTokens = outputTokensOf(usage);
        String content;
        try {
            content = responseContent(response);
        } catch (RuntimeException ex) {
            usageTracker.complete(reservation, false, usage);
            log.warn("AI call fallback: {}", FailureKind.SCHEMA_ERROR.name());
            return Optional.empty();
        }

        try {
            T parsed = converter.convert(content);
            if (parsed == null) {
                throw new IllegalStateException("empty structured response");
            }
            usageTracker.complete(reservation, true, usage);
            return Optional.of(parsed);
        } catch (RuntimeException ex) {
            usageTracker.complete(reservation, false, usage);
            log.warn("AI call fallback: {}", FailureKind.SCHEMA_ERROR.name());
            return Optional.empty();
        }
    }

    private Prompt buildPrompt(String systemPrompt, String userMessage, String jsonSchema, Duration timeout) {
        OpenAiChatModel.ResponseFormat responseFormat = OpenAiChatModel.ResponseFormat.builder()
                .type(OpenAiChatModel.ResponseFormat.Type.JSON_SCHEMA)
                .jsonSchema(jsonSchema)
                .strict(true)
                .build();
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(properties.effectiveModel())
                .maxCompletionTokens(properties.effectiveMaxCompletionTokens())
                .reasoningEffort(properties.effectiveReasoningEffort())
                .store(properties.isStore())
                .timeout(timeout)
                .maxRetries(0)
                .responseFormat(responseFormat)
                .build();
        return new Prompt(List.of(new SystemMessage(systemPrompt), new UserMessage(userMessage)), options);
    }

    private ChatResponse invokeWithTimeout(ChatModel chatModel, Prompt prompt, Duration timeout)
            throws InterruptedException, ExecutionException, TimeoutException {
        Future<ChatResponse> future;
        try {
            future = executor.submit(() -> chatModel.call(prompt));
        } catch (RejectedExecutionException ex) {
            throw new IllegalStateException("executor rejected call", ex);
        }
        try {
            return future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException ex) {
            future.cancel(true);
            throw ex;
        }
    }

    private static String responseContent(ChatResponse response) {
        if (response == null || response.getResults() == null || response.getResults().isEmpty()) {
            throw new IllegalStateException("no generations");
        }
        if (response.getResult() == null || response.getResult().getOutput() == null) {
            throw new IllegalStateException("no output");
        }
        String content = response.getResult().getOutput().getText();
        if (content == null || content.isBlank()) {
            throw new IllegalStateException("empty content");
        }
        return content;
    }

    private static Usage usageOf(ChatResponse response) {
        if (response == null || response.getMetadata() == null) {
            return null;
        }
        return response.getMetadata().getUsage();
    }

    private static long outputTokensOf(Usage usage) {
        if (usage == null) {
            return 0;
        }
        Integer completion = usage.getCompletionTokens();
        return completion == null ? 0 : Math.max(0, completion);
    }

    private static FailureKind classify(Throwable throwable) {
        for (Throwable cursor = throwable; cursor != null; cursor = cursor.getCause()) {
            if (isRateLimit(cursor)) {
                return FailureKind.RATE_LIMIT;
            }
        }
        for (Throwable cursor = throwable; cursor != null; cursor = cursor.getCause()) {
            if (isTimeout(cursor)) {
                return FailureKind.TIMEOUT;
            }
        }
        for (Throwable cursor = throwable; cursor != null; cursor = cursor.getCause()) {
            String name = cursor.getClass().getName();
            if (name.contains("InvalidData") || name.contains("Json") || name.contains("Jackson")) {
                return FailureKind.SCHEMA_ERROR;
            }
        }
        return FailureKind.ERROR;
    }

    private static boolean isRateLimit(Throwable throwable) {
        String name = throwable.getClass().getName();
        if (name.contains("RateLimit") || name.contains("TooManyRequests")) {
            return true;
        }
        Object status = statusCode(throwable);
        if (status instanceof Integer code && code == 429) {
            return true;
        }
        String message = throwable.getMessage();
        return message != null && message.contains("429");
    }

    private static Object statusCode(Throwable throwable) {
        try {
            return throwable.getClass().getMethod("statusCode").invoke(throwable);
        } catch (ReflectiveOperationException ex) {
            return null;
        }
    }

    private static boolean isTimeout(Throwable throwable) {
        String name = throwable.getClass().getName();
        return throwable instanceof TimeoutException
                || throwable instanceof java.net.SocketTimeoutException
                || throwable instanceof java.io.InterruptedIOException
                || name.contains("Timeout")
                || name.contains("InterruptedIOException");
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }

    private static final class CallSummary {
        long outputTokens;
        boolean success;
    }

    private enum FailureKind {
        DISABLED,
        NO_KEY,
        NO_MODEL,
        BUDGET_LIMIT,
        RATE_LIMIT,
        USAGE_ERROR,
        TIMEOUT,
        SCHEMA_ERROR,
        ERROR
    }
}
