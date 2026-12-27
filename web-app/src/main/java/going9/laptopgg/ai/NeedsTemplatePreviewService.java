package going9.laptopgg.ai;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class NeedsTemplatePreviewService {
    private static final String PREVIEW_CLIENT_KEY = "admin-preview";

    private final AiClient aiClient;

    public NeedsTemplatePreviewService(AiClient aiClient) {
        this.aiClient = aiClient;
    }

    public NeedsTemplatePreviewResponse preview(String rawText) {
        String text = AiText.prepare(rawText);

        long currentStarted = System.nanoTime();
        InterpretedNeeds current = current(text);
        long currentDurationMs = elapsedMs(currentStarted);

        long templateStarted = System.nanoTime();
        TemplateOutcome template = template(text);
        long templateDurationMs = elapsedMs(templateStarted);

        return new NeedsTemplatePreviewResponse(
                new NeedsTemplatePreviewResponse.TimedResult<>(current, currentDurationMs),
                new NeedsTemplatePreviewResponse.TimedResult<>(template.result(), templateDurationMs),
                template.dropped());
    }

    private InterpretedNeeds current(String text) {
        InterpretedNeeds rules = NeedsRules.interpret(text);
        if (text.isBlank()) {
            return rules;
        }
        try {
            Optional<AiNeedsDraft> draft = aiClient.callWithoutRateLimit(
                    AiNeedsDraft.class,
                    AiFeature.NEEDS,
                    PREVIEW_CLIENT_KEY,
                    NeedsInterpreter.SYSTEM_PROMPT,
                    text,
                    StrictJsonSchema.SCHEMA);
            return draft.map(value -> AiNeedsMerger.merge(text, rules, value)).orElse(rules);
        } catch (RuntimeException ex) {
            return rules;
        }
    }

    private TemplateOutcome template(String text) {
        NeedsTemplateResult empty = new NeedsTemplateResult(
                null, null, List.of(), null, List.of(), null, null, null,
                null, null, null, null, null, null, List.of(), List.of(), List.of());
        if (text.isBlank()) {
            return new TemplateOutcome(empty, List.of());
        }
        try {
            Optional<NeedsTemplateDraft> draft = aiClient.callWithoutRateLimit(
                    NeedsTemplateDraft.class,
                    AiFeature.NEEDS_TEMPLATE,
                    PREVIEW_CLIENT_KEY,
                    NeedsTemplatePrompt.SYSTEM_PROMPT,
                    text,
                    NeedsTemplateSchema.SCHEMA);
            if (draft.isEmpty()) {
                return new TemplateOutcome(empty, List.of());
            }
            NeedsTemplateValidator.Validation validation = NeedsTemplateValidator.validate(text, draft.get());
            return new TemplateOutcome(validation.result(), validation.dropped());
        } catch (RuntimeException ex) {
            return new TemplateOutcome(empty, List.of());
        }
    }

    private static long elapsedMs(long startedNanos) {
        return Math.max(0L, (System.nanoTime() - startedNanos) / 1_000_000L);
    }

    private record TemplateOutcome(NeedsTemplateResult result, List<NeedsTemplatePreviewResponse.DroppedValue> dropped) {
    }
}
