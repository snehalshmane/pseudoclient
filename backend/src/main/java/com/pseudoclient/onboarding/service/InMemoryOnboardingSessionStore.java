package com.pseudoclient.onboarding.service;

import com.pseudoclient.onboarding.config.OnboardingProperties;
import com.pseudoclient.onboarding.domain.OnboardingSession;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Transient, in-memory session store. Entries are never persisted as drafts and are
 * discarded when the session is removed (sign-out) or expires.
 */
@Component
public class InMemoryOnboardingSessionStore {

    private final Map<String, OnboardingSession> sessions = new ConcurrentHashMap<>();
    private final OnboardingProperties properties;

    public InMemoryOnboardingSessionStore(OnboardingProperties properties) {
        this.properties = properties;
    }

    public OnboardingSession create() {
        String id = UUID.randomUUID().toString();
        OnboardingSession session = new OnboardingSession(id);
        sessions.put(id, session);
        return session;
    }

    public Optional<OnboardingSession> find(String sessionId) {
        return Optional.ofNullable(sessions.get(sessionId));
    }

    public void remove(String sessionId) {
        sessions.remove(sessionId);
    }

    public int size() {
        return sessions.size();
    }

    public void clear() {
        sessions.clear();
    }

    @Scheduled(fixedDelayString = "${pseudoclient.session.cleanup-interval-ms:900000}")
    public void evictExpired() {
        long ttlMinutes = properties.session() == null ? 120 : properties.session().ttlMinutes();
        Instant cutoff = Instant.now().minus(Duration.ofMinutes(ttlMinutes));
        sessions.entrySet().removeIf(entry -> entry.getValue().getUpdatedAt().isBefore(cutoff));
    }
}
