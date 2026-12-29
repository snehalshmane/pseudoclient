package com.pseudoclient.onboarding.events;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public record ApplicationSubmittedEvent(
        String applicationReference,
        String sessionId,
        String incomingStatus,
        String triggerTimestamp,
        Instant triggeredAt
) {
    public static final String REQUIRED_INCOMING_STATUS = "Submitted for compliance review";

    private static final DateTimeFormatter DISPLAY_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    public ApplicationSubmittedEvent {
        if (applicationReference == null || applicationReference.isBlank()) {
            throw new IllegalArgumentException("Application reference is required.");
        }
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("Session id is required.");
        }
        if (!REQUIRED_INCOMING_STATUS.equals(incomingStatus)) {
            throw new IllegalArgumentException("Incoming application status must be Submitted for compliance review.");
        }
        if (triggeredAt == null) {
            throw new IllegalArgumentException("Trigger timestamp is required.");
        }
        triggerTimestamp = DISPLAY_FORMAT.format(LocalDateTime.ofInstant(triggeredAt, ZoneId.systemDefault()));
    }

    public static ApplicationSubmittedEvent of(String applicationReference, String sessionId,
                                               String incomingStatus, Instant triggeredAt) {
        return new ApplicationSubmittedEvent(applicationReference, sessionId, incomingStatus, null, triggeredAt);
    }
}
