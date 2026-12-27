package going9.laptopgg.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@ConfigurationProperties(prefix = "laptopgg.ai")
public class AiProperties {
    public static final String DEFAULT_MODEL = "gpt-6-luna";
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(5);
    public static final Duration WARMUP_TIMEOUT = Duration.ofSeconds(20);
    public static final int DEFAULT_MAX_COMPLETION_TOKENS = 400;
    public static final String DEFAULT_REASONING_EFFORT = "none";

    private boolean enabled = false;
    private String apiKey = "";
    private String model = DEFAULT_MODEL;
    private double dailyLimitUsd = 1.0;
    private double monthlyLimitUsd = 10.0;
    private double inputUsdPerMillion = 0.10;
    private double cachedInputUsdPerMillion = 0.01;
    private double outputUsdPerMillion = 0.50;
    private Duration timeout = DEFAULT_TIMEOUT;
    private int maxCompletionTokens = DEFAULT_MAX_COMPLETION_TOKENS;
    private String reasoningEffort = DEFAULT_REASONING_EFFORT;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String effectiveModel() {
        return model == null || model.isBlank() ? DEFAULT_MODEL : model.trim();
    }

    public double getDailyLimitUsd() {
        return dailyLimitUsd;
    }

    public void setDailyLimitUsd(double dailyLimitUsd) {
        this.dailyLimitUsd = dailyLimitUsd;
    }

    public double getMonthlyLimitUsd() {
        return monthlyLimitUsd;
    }

    public void setMonthlyLimitUsd(double monthlyLimitUsd) {
        this.monthlyLimitUsd = monthlyLimitUsd;
    }

    public double getInputUsdPerMillion() {
        return inputUsdPerMillion;
    }

    public void setInputUsdPerMillion(double inputUsdPerMillion) {
        this.inputUsdPerMillion = inputUsdPerMillion;
    }

    public double getCachedInputUsdPerMillion() {
        return cachedInputUsdPerMillion;
    }

    public void setCachedInputUsdPerMillion(double cachedInputUsdPerMillion) {
        this.cachedInputUsdPerMillion = cachedInputUsdPerMillion;
    }

    public double getOutputUsdPerMillion() {
        return outputUsdPerMillion;
    }

    public void setOutputUsdPerMillion(double outputUsdPerMillion) {
        this.outputUsdPerMillion = outputUsdPerMillion;
    }

    public Duration getTimeout() {
        return timeout;
    }

    public void setTimeout(Duration timeout) {
        this.timeout = timeout;
    }

    public Duration effectiveTimeout() {
        return timeout == null || timeout.isZero() || timeout.isNegative() ? DEFAULT_TIMEOUT : timeout;
    }

    public int getMaxCompletionTokens() {
        return maxCompletionTokens;
    }

    public void setMaxCompletionTokens(int maxCompletionTokens) {
        this.maxCompletionTokens = maxCompletionTokens;
    }

    public int effectiveMaxCompletionTokens() {
        return maxCompletionTokens <= 0 ? DEFAULT_MAX_COMPLETION_TOKENS : maxCompletionTokens;
    }

    public String getReasoningEffort() {
        return reasoningEffort;
    }

    public void setReasoningEffort(String reasoningEffort) {
        this.reasoningEffort = reasoningEffort;
    }

    public String effectiveReasoningEffort() {
        return reasoningEffort == null || reasoningEffort.isBlank()
                ? DEFAULT_REASONING_EFFORT : reasoningEffort.trim();
    }

    public long dailyLimitMicros() {
        return usdToMicros(dailyLimitUsd);
    }

    public long monthlyLimitMicros() {
        return usdToMicros(monthlyLimitUsd);
    }

    public double effectiveInputUsdPerMillion() {
        return nonNegative(inputUsdPerMillion);
    }

    public double effectiveCachedInputUsdPerMillion() {
        return nonNegative(cachedInputUsdPerMillion);
    }

    public double effectiveOutputUsdPerMillion() {
        return nonNegative(outputUsdPerMillion);
    }

    private static long usdToMicros(double usd) {
        if (!Double.isFinite(usd) || usd <= 0) {
            return 0;
        }
        return Math.round(usd * 1_000_000.0);
    }

    private static double nonNegative(double value) {
        return Double.isFinite(value) && value > 0 ? value : 0;
    }
}
