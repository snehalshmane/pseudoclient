package com.pseudoclient.onboarding.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

import java.util.List;

@ConfigurationProperties(prefix = "pseudoclient")
public record OnboardingProperties(Storage storage, Session session, Decision decision) {

    @ConstructorBinding
    public OnboardingProperties(Storage storage, Session session, Decision decision) {
        this.storage = storage;
        this.session = session;
        this.decision = decision == null ? new Decision(null, null, null, null, null) : decision;
    }

    public OnboardingProperties(Storage storage, Session session) {
        this(storage, session, null);
    }

    public record Storage(String uploadDir, long maxFileSizeBytes) {
    }

    public record Session(long ttlMinutes) {
    }

    public record Decision(Integer corePoolSize, Integer maxPoolSize, Integer queueCapacity,
                           Long timeoutSeconds, Policy policy) {

        public Decision {
            corePoolSize = corePoolSize == null ? 2 : corePoolSize;
            maxPoolSize = maxPoolSize == null ? 4 : maxPoolSize;
            queueCapacity = queueCapacity == null ? 100 : queueCapacity;
            timeoutSeconds = timeoutSeconds == null ? 300L : timeoutSeconds;
        }

        public Policy referencePolicy() {
            return policy == null ? new Policy(null, null, null) : policy;
        }
    }

    public record Policy(List<String> euMemberStates, List<String> prohibitedNaceCodes,
                         List<String> sanctionedHighRiskCountries) {
    }
}
