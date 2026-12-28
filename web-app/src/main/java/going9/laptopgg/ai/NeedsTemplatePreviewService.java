package going9.laptopgg.ai;

import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

@Service
public class NeedsTemplatePreviewService {
    private static final String PREVIEW_CLIENT_KEY = "admin-preview";
    private static final int TEMPLATE_MAX_COMPLETION_TOKENS = 800;
    private static final int INSTRUCTIONS_MAX_LENGTH = 8_000;

    private final AiClient aiClient;
    private final NeedsTemplateCatalog catalog;

    public NeedsTemplatePreviewService(AiClient aiClient, NeedsTemplateCatalog catalog) {
        this.aiClient = aiClient;
        this.catalog = catalog;
    }

    public NeedsTemplatePreviewResponse preview(String rawText) {
        return preview(rawText, null, true);
    }

    public NeedsTemplatePreviewResponse preview(String rawText, String instructions, boolean includeCurrent) {
        if (instructions != null && instructions.length() > INSTRUCTIONS_MAX_LENGTH) {
            throw new IllegalArgumentException("instructions는 8000자 이하로 입력해 주세요.");
        }
        String text = AiText.prepare(rawText);

        InterpretedNeeds current = null;
        long currentMs = 0;
        if (includeCurrent) {
            long currentStarted = System.nanoTime();
            current = current(text);
            currentMs = elapsedMs(currentStarted);
        }

        long templateStarted = System.nanoTime();
        TemplateOutcome template = template(text, instructions);
        long templateMs = elapsedMs(templateStarted);

        return new NeedsTemplatePreviewResponse(
                current,
                currentMs,
                template.result(),
                templateMs,
                template.raw(),
                template.dropped(),
                template.downgraded());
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

    private TemplateOutcome template(String text, String instructions) {
        NeedsTemplateResult empty = emptyTemplate();
        if (text.isBlank()) {
            return new TemplateOutcome(empty, null, List.of(), List.of());
        }
        try {
            Optional<NeedsTemplateDraft> draft = aiClient.callWithoutRateLimit(
                    NeedsTemplateDraft.class,
                    AiFeature.NEEDS_TEMPLATE,
                    PREVIEW_CLIENT_KEY,
                    NeedsTemplatePrompt.systemPrompt(catalog, instructions),
                    text,
                    catalog.schemaJson(),
                    TEMPLATE_MAX_COMPLETION_TOKENS);
            if (draft.isEmpty()) {
                return new TemplateOutcome(empty, null, List.of(), List.of());
            }
            NeedsTemplateValidator.Validation validation = NeedsTemplateValidator.validate(text, draft.get(), catalog);
            return new TemplateOutcome(
                    validation.result(), draft.get(), validation.dropped(), validation.downgraded());
        } catch (RuntimeException ex) {
            return new TemplateOutcome(empty, null, List.of(), List.of());
        }
    }

    private NeedsTemplateResult emptyTemplate() {
        LinkedHashMap<String, NeedsTemplateResult.FieldValue> fields = new LinkedHashMap<>();
        for (NeedsTemplateCatalog.Field field : catalog.fields()) {
            fields.put(field.key(), new NeedsTemplateResult.FieldValue(null, null, null));
        }
        return new NeedsTemplateResult(
                Collections.unmodifiableMap(fields), null, List.of(), null, List.of(), null);
    }

    private static long elapsedMs(long startedNanos) {
        return Math.max(0L, (System.nanoTime() - startedNanos) / 1_000_000L);
    }

    private record TemplateOutcome(
            NeedsTemplateResult result,
            NeedsTemplateDraft raw,
            List<NeedsTemplatePreviewResponse.Dropped> dropped,
            List<NeedsTemplatePreviewResponse.Downgraded> downgraded
    ) {
    }
}
