package going9.laptopgg.ai;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Optional;

@Service
public class NeedsInterpreter {
    static final int MAX_COMPLETION_TOKENS = 800;

    private final AiClient aiClient;
    private final NeedsTemplateCatalog catalog;
    private final InterpretationCache<InterpretedNeeds> cache;

    public NeedsInterpreter(AiClient aiClient, NeedsTemplateCatalog catalog, Clock clock) {
        this.aiClient = aiClient;
        this.catalog = catalog;
        this.cache = new InterpretationCache<>(clock);
    }

    public InterpretedNeeds interpret(String text, String clientKey) {
        String prepared = AiText.prepare(text);
        if (prepared.isBlank()) {
            return InterpretedNeeds.failed();
        }
        String key = AiText.cacheKey(prepared);
        InterpretedNeeds cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        try {
            Optional<NeedsTemplateDraft> draft = aiClient.call(
                    NeedsTemplateDraft.class,
                    AiFeature.NEEDS_TEMPLATE,
                    clientKey,
                    NeedsTemplatePrompt.systemPrompt(catalog),
                    prepared,
                    catalog.schemaJson(),
                    MAX_COMPLETION_TOKENS);
            if (draft.isEmpty()) {
                return InterpretedNeeds.failed();
            }
            NeedsTemplateValidator.Validation validation = NeedsTemplateValidator.validate(
                    prepared, draft.get(), catalog);
            InterpretedNeeds result = new InterpretedNeeds(
                    true,
                    validation.result().category(),
                    validation.result().also(),
                    validation.result().budget(),
                    validation.changes(),
                    validation.result().unmatched());
            cache.put(key, result);
            return result;
        } catch (RuntimeException ex) {
            return InterpretedNeeds.failed();
        }
    }
}
