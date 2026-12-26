package going9.laptopgg.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

@Component
@Profile("!test")
class AiWarmup {
    static final String SENTENCE = "예산은 100만원이에요.";
    private static final String SYSTEM_PROMPT = """
            노트북 구매 요구사항을 정리하는 해석기다.
            문장에 있는 값만 쓰고 나머지는 null 또는 빈 목록으로 둔다.
            """;
    private static final Logger log = LoggerFactory.getLogger(AiWarmup.class);
    private static final BeanOutputConverter<AiNeedsDraft> CONVERTER =
            new BeanOutputConverter<>(AiNeedsDraft.class);
    private static final String SCHEMA = StrictJsonSchema.fromConverter(CONVERTER);

    private final AiClient aiClient;
    private final AtomicBoolean started = new AtomicBoolean();

    AiWarmup(AiClient aiClient) {
        this.aiClient = aiClient;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        if (!aiClient.isWarmupConfigured() || !started.compareAndSet(false, true)) {
            return;
        }
        Thread.ofVirtual().name("ai-warmup").start(this::attempt);
    }

    void attempt() {
        try {
            aiClient.call(
                    AiFeature.WARMUP,
                    "warmup",
                    SYSTEM_PROMPT,
                    SENTENCE,
                    SCHEMA,
                    CONVERTER,
                    AiProperties.WARMUP_TIMEOUT,
                    false);
        } catch (RuntimeException ex) {
            log.warn("AI warmup failed: {}", ex.getClass().getSimpleName());
        }
    }
}
