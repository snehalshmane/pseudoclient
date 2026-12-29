package com.pseudoclient.onboarding.repository;

import com.pseudoclient.onboarding.decision.DecisionRecord;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Component
public class InMemorySubmittedApplicationStore {

    public static final String SUBMITTED_STATUS = "Submitted for compliance review";

    private final Map<String, SubmittedApplicationState> byReference = new HashMap<>();
    private final Map<String, String> referenceBySessionId = new HashMap<>();
    private final Map<String, FailureNotice> failureNotices = new HashMap<>();

    public synchronized void commit(SubmittedSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        String reference = snapshot.applicationReference();
        String sessionId = snapshot.sessionId();
        if (reference == null || reference.isBlank() || sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("Submitted snapshot requires an application reference and session id.");
        }
        if (byReference.containsKey(reference) || referenceBySessionId.containsKey(sessionId)) {
            throw new IllegalStateException("Submitted application snapshot is already committed.");
        }
        byReference.put(reference, new SubmittedApplicationState(snapshot, SUBMITTED_STATUS, null));
        referenceBySessionId.put(sessionId, reference);
    }

    public synchronized Optional<SubmittedApplicationState> findByApplicationReference(String applicationReference) {
        return Optional.ofNullable(byReference.get(applicationReference));
    }

    public synchronized Optional<SubmittedApplicationState> findBySessionId(String sessionId) {
        String reference = referenceBySessionId.get(sessionId);
        return reference == null ? Optional.empty() : Optional.ofNullable(byReference.get(reference));
    }

    public synchronized SubmittedApplicationState commitDecision(String applicationReference,
                                                                 DecisionRecord decisionRecord) {
        Objects.requireNonNull(decisionRecord, "decisionRecord");
        SubmittedApplicationState current = byReference.get(applicationReference);
        if (current == null) {
            throw new IllegalStateException("Submitted application not found for decision commit.");
        }
        if (current.decisionRecord() != null) {
            throw new IllegalStateException(
                    "Modification blocked on read-only " + current.decisionRecord().decisionOutcome() + " decision record.");
        }
        if (!SUBMITTED_STATUS.equals(current.status())) {
            throw new IllegalStateException("Only an application in Submitted for compliance review can be decided.");
        }
        if (!applicationReference.equals(decisionRecord.applicationReference())) {
            throw new IllegalArgumentException("Decision record application reference does not match the submission.");
        }
        SubmittedApplicationState updated = new SubmittedApplicationState(
                current.snapshot(), decisionRecord.decisionOutcome(), decisionRecord);
        byReference.put(applicationReference, updated);
        failureNotices.remove(applicationReference);
        return updated;
    }

    public synchronized void recordFailureNotice(String applicationReference, String uiMessage, String backendMessage) {
        failureNotices.put(applicationReference, new FailureNotice(uiMessage, backendMessage));
    }

    public synchronized Optional<FailureNotice> failureNotice(String applicationReference) {
        return Optional.ofNullable(failureNotices.get(applicationReference));
    }

    public synchronized void clearFailureNotice(String applicationReference) {
        failureNotices.remove(applicationReference);
    }

    public record FailureNotice(String uiMessage, String backendMessage) {
    }

    public synchronized int count() {
        return byReference.size();
    }

    public record SubmittedApplicationState(
            SubmittedSnapshot snapshot,
            String status,
            DecisionRecord decisionRecord
    ) {
        public String applicationReference() {
            return snapshot.applicationReference();
        }

        public String sessionId() {
            return snapshot.sessionId();
        }
    }
}
