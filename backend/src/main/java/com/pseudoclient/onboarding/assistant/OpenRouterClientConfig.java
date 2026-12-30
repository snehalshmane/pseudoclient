package com.pseudoclient.onboarding.assistant;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/** Transport configuration for the dedicated OpenRouter client. */
@Configuration
public class OpenRouterClientConfig {

    @Bean
    public RestClient openRouterRestClient(OpenRouterProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(properties.connectTimeoutMs() > 0
                ? properties.connectTimeoutMs() : 5000L));
        factory.setReadTimeout(Duration.ofMillis(properties.readTimeoutMs() > 0
                ? properties.readTimeoutMs() : 30000L));
        return RestClient.builder().requestFactory(factory).build();
    }
}
