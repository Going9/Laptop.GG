package going9.laptopgg.ai;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
class AiConfiguration {
    @Bean
    AiClient aiClient(
            AiProperties properties,
            AiCallLimiter limiter,
            AiUsageTracker usageTracker,
            Clock clock,
            ObjectProvider<ChatModel> chatModels,
            @Value("${spring.ai.openai.api-key:}") String apiKey,
            @Value("${spring.ai.openai.chat.api-key:}") String chatApiKey
    ) {
        String resolvedKey = StringUtils.hasText(apiKey) ? apiKey : chatApiKey;
        return new AiClient(properties, limiter, usageTracker, clock, chatModels::getIfUnique, resolvedKey);
    }
}
