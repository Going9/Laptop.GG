package going9.laptopgg.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

@Component
@Profile("!test")
class AiWarmup {
    static final String SENTENCE = "예산은 100만원이에요.";
    private static final Logger log = LoggerFactory.getLogger(AiWarmup.class);

    private final AiClient aiClient;
    private final NeedsTemplateCatalog catalog;
    private final AtomicBoolean started = new AtomicBoolean();

    AiWarmup(AiClient aiClient, NeedsTemplateCatalog catalog) {
        this.aiClient = aiClient;
        this.catalog = catalog;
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
            aiClient.callFor(
                    NeedsTemplateDraft.class,
                    AiFeature.WARMUP,
                    "warmup",
                    NeedsTemplatePrompt.systemPrompt(catalog),
                    SENTENCE,
                    catalog.schemaJson(),
                    AiProperties.WARMUP_TIMEOUT,
                    false,
                    NeedsInterpreter.MAX_COMPLETION_TOKENS);
        } catch (RuntimeException ex) {
            log.warn("AI warmup failed: {}", ex.getClass().getSimpleName());
        }
    }
}
