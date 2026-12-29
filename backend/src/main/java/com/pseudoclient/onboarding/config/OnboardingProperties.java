package com.pseudoclient.onboarding.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "pseudoclient")
public record OnboardingProperties(Storage storage, Session session) {

    public record Storage(String uploadDir, long maxFileSizeBytes) {
    }

    public record Session(long ttlMinutes) {
    }
}
