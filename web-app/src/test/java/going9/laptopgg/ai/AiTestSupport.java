package going9.laptopgg.ai;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.Supplier;

final class AiTestSupport {
    private static final AtomicInteger DATABASE_SEQUENCE = new AtomicInteger();

    private AiTestSupport() {
    }

    static final class MutableClock extends Clock {
        private Instant instant;
        private final ZoneId zone;

        MutableClock(Instant instant) {
            this(instant, ZoneOffset.UTC);
        }

        MutableClock(Instant instant, ZoneId zone) {
            this.instant = instant;
            this.zone = zone;
        }

        void setInstant(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration duration) {
            this.instant = this.instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableClock(instant, zone);
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    static final class FakeChatModel implements ChatModel {
        private final AtomicInteger calls = new AtomicInteger();
        private final List<Prompt> prompts = new CopyOnWriteArrayList<>();
        private final Function<Prompt, ChatResponse> responder;

        FakeChatModel(Function<Prompt, ChatResponse> responder) {
            this.responder = responder;
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            calls.incrementAndGet();
            prompts.add(prompt);
            return responder.apply(prompt);
        }

        int calls() {
            return calls.get();
        }

        List<Prompt> prompts() {
            return prompts;
        }
    }

    static final class Fixture implements AutoCloseable {
        final AiProperties props = new AiProperties();
        final MutableClock clock = new MutableClock(Instant.parse("2026-12-25T03:00:00Z"));
        final FakeChatModel model;
        final AiCallLimiter limiter;
        final AiUsageStore store;
        final AiUsageTracker tracker;
        final AiUsageReport report;
        final AiClient client;
        final NeedsInterpreter needs;
        final ProductTextInterpreter product;

        private Fixture(FakeChatModel model, Supplier<ChatModel> modelSupplier, boolean enabled, String apiKey) {
            this.model = model;
            props.setEnabled(enabled);
            props.setModel(AiProperties.DEFAULT_MODEL);
            limiter = new AiCallLimiter(clock);
            String url = "jdbc:h2:mem:ai_test_" + DATABASE_SEQUENCE.incrementAndGet()
                    + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE";
            DriverManagerDataSource dataSource = new DriverManagerDataSource(url, "sa", "");
            JdbcClient jdbcClient = JdbcClient.create(dataSource);
            store = new AiUsageStore(jdbcClient, clock);
            tracker = new AiUsageTracker(store, props, clock);
            report = new AiUsageReport(store, props, clock);
            client = new AiClient(props, limiter, tracker, clock, modelSupplier, apiKey);
            needs = new NeedsInterpreter(client, clock);
            product = new ProductTextInterpreter(client, clock);
        }

        static Fixture fake(Function<Prompt, ChatResponse> responder) {
            FakeChatModel fake = new FakeChatModel(responder);
            return new Fixture(fake, () -> fake, true, "test-key");
        }

        static Fixture disabled(Function<Prompt, ChatResponse> responder) {
            FakeChatModel fake = new FakeChatModel(responder);
            return new Fixture(fake, () -> fake, false, "test-key");
        }

        static Fixture keyless(Function<Prompt, ChatResponse> responder) {
            FakeChatModel fake = new FakeChatModel(responder);
            return new Fixture(fake, () -> fake, true, "");
        }

        static Fixture withSupplier(Supplier<ChatModel> supplier, boolean enabled, String apiKey) {
            return new Fixture(null, supplier, enabled, apiKey);
        }

        @Override
        public void close() {
            client.close();
        }
    }

    static ChatResponse chatResponse(String content) {
        return chatResponse(content, 100, 20L, 50);
    }

    static ChatResponse chatResponse(String content, int promptTokens, long cachedTokens, int completionTokens) {
        ChatResponseMetadata metadata = ChatResponseMetadata.builder()
                .usage(new DefaultUsage(
                        promptTokens,
                        completionTokens,
                        promptTokens + completionTokens,
                        null,
                        cachedTokens,
                        null))
                .build();
        return new ChatResponse(List.of(new Generation(new AssistantMessage(content))), metadata);
    }

    static String needsJson(
            Integer budgetWon,
            String primaryPurpose,
            String secondaryPurposesJson,
            String carry,
            String allowedOsJson,
            String priority,
            Double maxWeightKg,
            Integer minRamGb,
            Boolean ramUpgradeable,
            Integer minStorageGb,
            Integer minScreenInch,
            Integer maxScreenInch,
            String mustJson,
            String programsJson
    ) {
        return "{"
                + "\"budgetWon\":" + literal(budgetWon) + ","
                + "\"primaryPurpose\":" + quoted(primaryPurpose) + ","
                + "\"secondaryPurposes\":" + (secondaryPurposesJson == null ? "null" : secondaryPurposesJson) + ","
                + "\"carry\":" + quoted(carry) + ","
                + "\"allowedOs\":" + (allowedOsJson == null ? "null" : allowedOsJson) + ","
                + "\"hasWindowsLicense\":null,"
                + "\"priority\":" + quoted(priority) + ","
                + "\"maxWeightKg\":" + literal(maxWeightKg) + ","
                + "\"minRamGb\":" + literal(minRamGb) + ","
                + "\"ramUpgradeable\":" + literal(ramUpgradeable) + ","
                + "\"minStorageGb\":" + literal(minStorageGb) + ","
                + "\"minScreenInch\":" + literal(minScreenInch) + ","
                + "\"maxScreenInch\":" + literal(maxScreenInch) + ","
                + "\"must\":" + (mustJson == null ? "null" : mustJson) + ","
                + "\"programs\":" + (programsJson == null ? "null" : programsJson)
                + "}";
    }

    static String emptyNeedsJson() {
        return needsJson(null, null, null, null, null, null,
                null, null, null, null, null, null, null, null);
    }

    static String productJson(
            String modelCode,
            String manufacturer,
            String cpu,
            String gpu,
            Integer ramGb,
            Integer storageGb,
            Integer screenInch,
            Double weightKg,
            String os,
            Integer priceWon,
            Boolean ramUpgradeable
    ) {
        return "{"
                + "\"modelCode\":" + quoted(modelCode) + ","
                + "\"manufacturer\":" + quoted(manufacturer) + ","
                + "\"cpu\":" + quoted(cpu) + ","
                + "\"gpu\":" + quoted(gpu) + ","
                + "\"ramGb\":" + literal(ramGb) + ","
                + "\"storageGb\":" + literal(storageGb) + ","
                + "\"screenInch\":" + literal(screenInch) + ","
                + "\"weightKg\":" + literal(weightKg) + ","
                + "\"os\":" + quoted(os) + ","
                + "\"priceWon\":" + literal(priceWon) + ","
                + "\"ramUpgradeable\":" + literal(ramUpgradeable)
                + "}";
    }

    private static String literal(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof String string) {
            return "\"" + string.replace("\"", "\\\"") + "\"";
        }
        return value.toString();
    }

    private static String quoted(String value) {
        return value == null ? "null" : literal(value);
    }
}
