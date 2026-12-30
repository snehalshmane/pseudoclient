package com.pseudoclient.onboarding.assistant;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * Dedicated configuration for the OpenRouter third-party client.
 * The API key is intentionally absent: it is read only from OPENROUTER_API_KEY.
 */
@ConfigurationProperties(prefix = "pseudoclient.assistant.openrouter")
public record OpenRouterProperties(
        String model,
        String baseUrl,
        int maxTextCharacters,
        BigDecimal lowConfidenceThreshold,
        long connectTimeoutMs,
        long readTimeoutMs,
        BigDecimal extractionTimeoutSeconds,
        String retention,
        String logging,
        String training
) {
}
