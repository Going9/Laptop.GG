package going9.laptopgg.ai;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class AiConfiguration {
    @Bean
    AiClient aiClient(
            AiProperties properties,
            AiCallLimiter limiter,
            AiUsageTracker usageTracker
    ) {
        return new AiClient(properties, limiter, usageTracker, properties.getApiKey());
    }
}
