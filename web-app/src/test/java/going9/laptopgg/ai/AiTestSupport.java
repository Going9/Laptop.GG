package going9.laptopgg.ai;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

final class AiTestSupport {
    private static final AtomicInteger DATABASE_SEQUENCE = new AtomicInteger();
    static final JsonMapper MAPPER = JsonMapper.builder().build();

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

    record RecordedRequest(
            String method,
            String path,
            Map<String, List<String>> headers,
            String body
    ) {
        String header(String name) {
            for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
                if (entry.getKey().equalsIgnoreCase(name) && !entry.getValue().isEmpty()) {
                    return entry.getValue().get(0);
                }
            }
            return null;
        }

        JsonNode json() {
            return MAPPER.readTree(body);
        }
    }

    record FakeResponse(
            int status,
            String body,
            Duration beforeHeaders,
            Duration beforeBody
    ) {
        static FakeResponse ok(String body) {
            return new FakeResponse(200, body, Duration.ZERO, Duration.ZERO);
        }

        static FakeResponse status(int status, String body) {
            return new FakeResponse(status, body, Duration.ZERO, Duration.ZERO);
        }

        static FakeResponse delayed(String body, Duration beforeHeaders, Duration beforeBody) {
            return new FakeResponse(200, body, beforeHeaders, beforeBody);
        }
    }

    static final class FakeOpenAi implements AutoCloseable {
        private final HttpServer server;
        private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        private final AtomicInteger calls = new AtomicInteger();
        private final List<RecordedRequest> requests = new CopyOnWriteArrayList<>();
        private final Function<RecordedRequest, FakeResponse> responder;

        FakeOpenAi(Function<RecordedRequest, FakeResponse> responder) {
            this.responder = responder;
            try {
                server = HttpServer.create(
                        new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            } catch (IOException ex) {
                throw new IllegalStateException(ex);
            }
            server.setExecutor(executor);
            server.createContext("/", this::handle);
            server.start();
        }

        private void handle(HttpExchange exchange) throws IOException {
            calls.incrementAndGet();
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            RecordedRequest request = new RecordedRequest(
                    exchange.getRequestMethod(),
                    exchange.getRequestURI().getPath(),
                    Map.copyOf(exchange.getRequestHeaders()),
                    body);
            requests.add(request);
            FakeResponse response;
            try {
                response = responder.apply(request);
            } catch (Throwable ignored) {
                response = FakeResponse.status(500, "");
            }
            sleep(response.beforeHeaders());
            byte[] bytes = response.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(response.status(), bytes.length);
            if (!response.beforeBody().isZero()) {
                exchange.getResponseBody().flush();
                sleep(response.beforeBody());
            }
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(bytes);
            } catch (IOException ignored) {
                // The client may have timed out and closed the connection.
            }
        }

        private static void sleep(Duration duration) {
            if (duration == null || duration.isZero() || duration.isNegative()) {
                return;
            }
            try {
                Thread.sleep(duration.toMillis());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }

        String endpoint() {
            return "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/chat/completions";
        }

        int calls() {
            return calls.get();
        }

        List<RecordedRequest> requests() {
            return requests;
        }

        @Override
        public void close() {
            executor.shutdownNow();
            server.stop(0);
        }
    }

    static final class Fixture implements AutoCloseable {
        final AiProperties props = new AiProperties();
        final MutableClock clock = new MutableClock(Instant.parse("2026-12-25T03:00:00Z"));
        final FakeOpenAi model;
        final AiCallLimiter limiter;
        final JdbcClient jdbc;
        final AiUsageStore store;
        final AiUsageTracker tracker;
        final AiUsageReport report;
        final AiClient client;
        final NeedsTemplateCatalog catalog = new NeedsTemplateCatalog();
        final NeedsInterpreter needs;

        private Fixture(Function<RecordedRequest, FakeResponse> responder, boolean enabled, String apiKey) {
            this.model = new FakeOpenAi(responder);
            props.setEnabled(enabled);
            props.setModel(AiProperties.DEFAULT_MODEL);
            limiter = new AiCallLimiter(clock);
            String url = "jdbc:h2:mem:ai_test_" + DATABASE_SEQUENCE.incrementAndGet()
                    + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE";
            DriverManagerDataSource dataSource = new DriverManagerDataSource(url, "sa", "");
            jdbc = JdbcClient.create(dataSource);
            jdbc.sql("""
                    create table ai_usage (
                        usage_date date not null,
                        feature varchar(32) not null,
                        model varchar(64) not null,
                        calls int not null default 0,
                        failures int not null default 0,
                        input_tokens bigint not null default 0,
                        cached_input_tokens bigint not null default 0,
                        output_tokens bigint not null default 0,
                        cost_micro_usd bigint not null default 0,
                        primary key (usage_date, feature, model)
                    )
                    """).update();
            store = new AiUsageStore(jdbc);
            tracker = new AiUsageTracker(store, props, clock);
            report = new AiUsageReport(store, props, clock);
            client = new AiClient(props, limiter, tracker, apiKey, URI.create(model.endpoint()));
            needs = new NeedsInterpreter(client, catalog, clock);
        }

        static Fixture fake(Function<RecordedRequest, FakeResponse> responder) {
            return new Fixture(responder, true, "test-key");
        }

        static Fixture disabled(Function<RecordedRequest, FakeResponse> responder) {
            return new Fixture(responder, false, "test-key");
        }

        static Fixture keyless(Function<RecordedRequest, FakeResponse> responder) {
            return new Fixture(responder, true, "");
        }

        @Override
        public void close() {
            client.close();
            model.close();
        }
    }

    static FakeResponse chatResponse(String content) {
        return chatResponse(content, 100, 20L, 50);
    }

    static FakeResponse chatResponse(String content, int promptTokens, long cachedTokens, int completionTokens) {
        String response = "{"
                + "\"id\":\"chatcmpl-local-test\","
                + "\"object\":\"chat.completion\","
                + "\"created\":1766666666,"
                + "\"model\":\"gpt-6-luna\","
                + "\"choices\":[{"
                + "\"index\":0,"
                + "\"message\":{\"role\":\"assistant\",\"content\":\"" + escapeJson(content) + "\"},"
                + "\"finish_reason\":\"stop\"}],"
                + "\"usage\":{\"prompt_tokens\":" + promptTokens
                + ",\"completion_tokens\":" + completionTokens
                + ",\"total_tokens\":" + (promptTokens + completionTokens)
                + ",\"prompt_tokens_details\":{\"cached_tokens\":" + cachedTokens + "}}"
                + "}";
        return FakeResponse.ok(response);
    }

    static FakeResponse rawChoiceResponse(
            String content,
            String refusal,
            String finishReason,
            int promptTokens,
            long cachedTokens,
            int completionTokens
    ) {
        String message = "{"
                + "\"role\":\"assistant\","
                + "\"content\":" + (content == null ? "null" : "\"" + escapeJson(content) + "\"")
                + (refusal == null ? "" : ",\"refusal\":\"" + escapeJson(refusal) + "\"")
                + "}";
        String choice = "{"
                + "\"index\":0,"
                + "\"message\":" + message
                + (finishReason == null ? "" : ",\"finish_reason\":\"" + finishReason + "\"")
                + "}";
        String response = "{"
                + "\"choices\":[" + choice + "],"
                + "\"usage\":{\"prompt_tokens\":" + promptTokens
                + ",\"completion_tokens\":" + completionTokens
                + ",\"total_tokens\":" + (promptTokens + completionTokens)
                + ",\"prompt_tokens_details\":{\"cached_tokens\":" + cachedTokens + "}}"
                + "}";
        return FakeResponse.ok(response);
    }

    static String emptyDraftJson() {
        return MAPPER.writeValueAsString(new NeedsTemplateDraft(
                null, List.of(), null, List.of(), List.of()));
    }

    static String draftJson(String category, Integer budgetWon, String budgetQuote,
                            NeedsTemplateDraft.ChangeDraft... changes) {
        return MAPPER.writeValueAsString(new NeedsTemplateDraft(
                category,
                List.of(),
                budgetWon == null ? null : new NeedsTemplateDraft.BudgetDraft(budgetWon, budgetQuote),
                List.of(changes),
                List.of()));
    }

    static String needsJson(
            Integer budgetWon,
            String primaryPurpose,
            String secondaryPurposesJson,
            String carry,
            String allowedOsJson,
            Boolean hasWindowsLicense,
            String priority,
            Boolean ramUpgradeable,
            String mustJson
    ) {
        return "{"
                + "\"budgetWon\":" + literal(budgetWon) + ","
                + "\"primaryPurpose\":" + quoted(primaryPurpose) + ","
                + "\"secondaryPurposes\":" + (secondaryPurposesJson == null ? "null" : secondaryPurposesJson) + ","
                + "\"carry\":" + quoted(carry) + ","
                + "\"allowedOs\":" + (allowedOsJson == null ? "null" : allowedOsJson) + ","
                + "\"hasWindowsLicense\":" + literal(hasWindowsLicense) + ","
                + "\"priority\":" + quoted(priority) + ","
                + "\"ramUpgradeable\":" + literal(ramUpgradeable) + ","
                + "\"must\":" + (mustJson == null ? "null" : mustJson)
                + "}";
    }

    static String emptyNeedsJson() {
        return needsJson(null, null, null, null, null, null, null, null, null);
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    private static String literal(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof String string) {
            return "\"" + escapeJson(string) + "\"";
        }
        return value.toString();
    }

    private static String quoted(String value) {
        return value == null ? "null" : literal(value);
    }
}
