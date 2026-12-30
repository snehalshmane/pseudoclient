package com.pseudoclient.onboarding.assistant;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Map;

/**
 * Dedicated OpenRouter Chat Completions client. Holds the bearer-token transport,
 * reads OPENROUTER_API_KEY from the environment at call time, and maps provider
 * errors to LlmMappingException without exposing keys, document text, or values.
 */
@Component
public class OpenRouterClient {

    private static final Logger log = LoggerFactory.getLogger(OpenRouterClient.class);

    private final RestClient restClient;
    private final OpenRouterProperties properties;
    private final Environment environment;
    private final ObjectMapper objectMapper;
    private final String endpoint;

    @Autowired
    public OpenRouterClient(@Qualifier("openRouterRestClient") RestClient restClient,
                            OpenRouterProperties properties,
                            Environment environment) {
        this(restClient, properties, environment,
                new ObjectMapper().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS));
    }

    OpenRouterClient(RestClient restClient,
                     OpenRouterProperties properties,
                     Environment environment,
                     ObjectMapper objectMapper) {
        this.restClient = restClient;
        this.properties = properties;
        this.environment = environment;
        this.objectMapper = objectMapper;
        String baseUrl = properties.baseUrl() == null || properties.baseUrl().isBlank()
                ? "https://openrouter.ai/api/v1"
                : properties.baseUrl();
        this.endpoint = baseUrl.replaceAll("/+$", "") + "/chat/completions";
    }

    /** Returns choices[0].message.content from a successful completion. */
    public String complete(Map<String, Object> requestBody) {
        String apiKey = environment.getProperty("OPENROUTER_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("OpenRouter request blocked: credentials not configured.");
            throw new LlmMappingException("OpenRouter credentials unavailable.");
        }
        long startedAt = System.nanoTime();
        try {
            String responseBody = restClient.post()
                    .uri(endpoint)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .onStatus(status -> status.isError(), (request, response) -> {
                        throw new LlmMappingException(
                                "OpenRouter returned HTTP " + response.getStatusCode().value() + ".");
                    })
                    .body(String.class);
            String content = extractContent(responseBody);
            log.info("OpenRouter request completed: model={}, status=200, durationMs={}",
                    properties.model(), Duration.ofNanos(System.nanoTime() - startedAt).toMillis());
            return content;
        } catch (LlmMappingException ex) {
            log.warn("OpenRouter request failed: model={}, durationMs={}",
                    properties.model(), Duration.ofNanos(System.nanoTime() - startedAt).toMillis());
            throw ex;
        } catch (RuntimeException ex) {
            log.warn("OpenRouter request failed: model={}, durationMs={}",
                    properties.model(), Duration.ofNanos(System.nanoTime() - startedAt).toMillis());
            throw new LlmMappingException("OpenRouter request failed.", ex);
        }
    }

    private String extractContent(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (!content.isTextual()) {
                throw new LlmMappingException("OpenRouter response missing message content.");
            }
            return content.asText();
        } catch (LlmMappingException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new LlmMappingException("Malformed OpenRouter response.");
        }
    }
}
