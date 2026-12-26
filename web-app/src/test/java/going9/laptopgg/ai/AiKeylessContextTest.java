package going9.laptopgg.ai;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.ai.openai.api-key=",
        "laptopgg.ai.enabled=true"
})
class AiKeylessContextTest {
    @Autowired
    private ApplicationContext context;

    @Autowired
    private NeedsInterpreter needsInterpreter;

    @Autowired
    private ProductTextInterpreter productTextInterpreter;

    @Autowired
    private AiUsageReport aiUsageReport;

    @Test
    void contextLoadsWithoutApiKeyAndFallsBackToRules() {
        assertThat(needsInterpreter).isNotNull();
        assertThat(productTextInterpreter).isNotNull();
        assertThat(aiUsageReport).isNotNull();
        assertThat(context.getBeanNamesForType(ChatModel.class)).isNotEmpty();
        assertThat(context.getBeanNamesForType(AiWarmup.class)).isEmpty();

        InterpretedNeeds needs = needsInterpreter.interpret(
                "대학생이고 매일 통학합니다. 가끔 롤도 하고 영상 편집도 배워보고 싶어요. 예산은 120만원입니다.",
                "context-client");
        assertThat(needs.source()).isEqualTo(Source.RULES);
        assertThat(needs.budgetWon()).isEqualTo(1_200_000);
        assertThat(needs.primaryPurpose()).isEqualTo(going9.laptopgg.recommendation.Purpose.DOCUMENT);
        assertThat(needs.questions()).containsExactly(Question.OS);

        InterpretedProduct product = productTextInterpreter.interpret(
                "삼성전자 NT960XGK-K71A 16GB 512GB", "context-client");
        assertThat(product.source()).isEqualTo(Source.RULES);
        assertThat(product.modelCode()).isEqualTo("NT960XGK-K71A");
        assertThat(product.ramGb()).isEqualTo(16);
        assertThat(product.storageGb()).isEqualTo(512);
    }

    @Test
    void nonChatModelAutoConfigurationsAreDisabled() {
        assertThat(context.getBeanNamesForType(org.springframework.ai.embedding.EmbeddingModel.class)).isEmpty();
        assertThat(context.getBeanNamesForType(org.springframework.ai.image.ImageModel.class)).isEmpty();
        assertThat(context.getBeanNamesForType(org.springframework.ai.moderation.ModerationModel.class)).isEmpty();
        assertThat(context.getBeanNamesForType(org.springframework.ai.audio.transcription.TranscriptionModel.class)).isEmpty();
        assertThat(context.getBeanNamesForType(org.springframework.ai.audio.tts.TextToSpeechModel.class)).isEmpty();
    }
}
