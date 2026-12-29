package com.pseudoclient.onboarding.decision;

import com.pseudoclient.onboarding.config.OnboardingProperties;
import com.pseudoclient.onboarding.decision.BankPolicyReferenceDataService.PolicyReferenceDataUnavailableException;
import com.pseudoclient.onboarding.events.ApplicationSubmittedEvent;
import com.pseudoclient.onboarding.repository.InMemorySubmittedApplicationStore;
import com.pseudoclient.onboarding.repository.InMemorySubmittedApplicationStore.SubmittedApplicationState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

@Service
public class DecisionEvaluationService {

    private static final Logger log = LoggerFactory.getLogger(DecisionEvaluationService.class);
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final long MAX_DURATION_MILLIS = 300_000L;

    private final InMemorySubmittedApplicationStore submittedStore;
    private final DecisionConcurrencyGuard concurrencyGuard;
    private final BankPolicyEvaluator policyEvaluator;
    private final DecisionRecordIdGenerator recordIdGenerator;
    private final CorporateCustomerIdGenerator customerIdGenerator;
    private final OnboardingProperties properties;
    private final Clock clock;

    @Autowired
    public DecisionEvaluationService(InMemorySubmittedApplicationStore submittedStore,
                                     DecisionConcurrencyGuard concurrencyGuard,
                                     BankPolicyEvaluator policyEvaluator,
                                     DecisionRecordIdGenerator recordIdGenerator,
                                     CorporateCustomerIdGenerator customerIdGenerator,
                                     OnboardingProperties properties) {
        this(submittedStore, concurrencyGuard, policyEvaluator, recordIdGenerator, customerIdGenerator,
                properties, Clock.systemDefaultZone());
    }

    public DecisionEvaluationService(InMemorySubmittedApplicationStore submittedStore,
                                     DecisionConcurrencyGuard concurrencyGuard,
                                     BankPolicyEvaluator policyEvaluator,
                                     DecisionRecordIdGenerator recordIdGenerator,
                                     CorporateCustomerIdGenerator customerIdGenerator,
                                     OnboardingProperties properties,
                                     Clock clock) {
        this.submittedStore = submittedStore;
        this.concurrencyGuard = concurrencyGuard;
        this.policyEvaluator = policyEvaluator;
        this.recordIdGenerator = recordIdGenerator;
        this.customerIdGenerator = customerIdGenerator;
        this.properties = properties;
        this.clock = clock;
    }

    public Optional<DecisionRecord> evaluate(ApplicationSubmittedEvent event) {
        if (event == null || !ApplicationSubmittedEvent.REQUIRED_INCOMING_STATUS.equals(event.incomingStatus())) {
            return Optional.empty();
        }
        String applicationReference = event.applicationReference();
        Optional<SubmittedApplicationState> initial = submittedStore.findByApplicationReference(applicationReference);
        if (initial.isEmpty()) {
            return Optional.empty();
        }
        SubmittedApplicationState initialState = initial.get();
        if (initialState.decisionRecord() != null || !InMemorySubmittedApplicationStore.SUBMITTED_STATUS.equals(initialState.status())) {
            logAlreadyDecided(initialState);
            return Optional.empty();
        }

        if (!concurrencyGuard.tryAcquire(applicationReference)) {
            log.info("Duplicate concurrent onboarding decision trigger blocked.");
            return Optional.empty();
        }
        try {
            return runEvaluation(event);
        } finally {
            concurrencyGuard.release(applicationReference);
        }
    }

    private Optional<DecisionRecord> runEvaluation(ApplicationSubmittedEvent event) {
        String applicationReference = event.applicationReference();
        try {
            Optional<SubmittedApplicationState> current = submittedStore.findByApplicationReference(applicationReference);
            if (current.isEmpty()) {
                return Optional.empty();
            }
            SubmittedApplicationState state = current.get();
            if (state.decisionRecord() != null
                    || !InMemorySubmittedApplicationStore.SUBMITTED_STATUS.equals(state.status())) {
                logAlreadyDecided(state);
                return Optional.empty();
            }

            long timeoutMillis = effectiveTimeoutMillis();
            long elapsedMillis = elapsedMillis(event.triggeredAt());
            if (elapsedMillis > timeoutMillis) {
                log.warn("Onboarding decision evaluation timed out after 300 seconds.");
                return Optional.empty();
            }

            List<RuleOutcome> outcomes = policyEvaluator.evaluateAll(state.snapshot());
            elapsedMillis = elapsedMillis(event.triggeredAt());
            if (elapsedMillis > timeoutMillis) {
                log.warn("Onboarding decision evaluation timed out after 300 seconds.");
                return Optional.empty();
            }

            if (!policyEvaluator.allPassed(outcomes)) {
                log.info("Automated policy evaluation completed with non-passing rule outcomes for {}.", applicationReference);
                return Optional.empty();
            }

            String decisionRecordId = recordIdGenerator.next();
            String customerId = customerIdGenerator.next();
            String decisionTimestamp = TIMESTAMP_FORMAT.format(
                    LocalDateTime.ofInstant(Instant.now(clock), ZoneId.systemDefault()));
            DecisionRecord record = DecisionRecord.active(
                    decisionRecordId,
                    applicationReference,
                    customerId,
                    decisionTimestamp,
                    formatDuration(elapsedMillis),
                    outcomes
            );

            submittedStore.commitDecision(applicationReference, record);
            return Optional.of(record);
        } catch (PolicyReferenceDataUnavailableException ex) {
            log.warn(PolicyReferenceDataUnavailableException.MESSAGE);
            return Optional.empty();
        } catch (Exception ex) {
            log.error("Onboarding decision evaluation failed due to system error. {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private long effectiveTimeoutMillis() {
        long configuredMillis = properties.decision().timeoutSeconds() * 1000L;
        return Math.min(configuredMillis, MAX_DURATION_MILLIS);
    }

    private long elapsedMillis(Instant startedAt) {
        return Math.max(0L, Duration.between(startedAt, Instant.now(clock)).toMillis());
    }

    private static String formatDuration(long elapsedMillis) {
        long hundredths = elapsedMillis / 10L;
        return String.format(java.util.Locale.ROOT, "%d.%02d", hundredths / 100L, hundredths % 100L);
    }

    private static void logAlreadyDecided(SubmittedApplicationState state) {
        if (DecisionRecord.OUTCOME_ACTIVE.equals(state.status())) {
            log.info("Decision trigger ignored for already Active application.");
        } else if (DecisionRecord.OUTCOME_REJECTED.equals(state.status())) {
            log.info("Decision trigger ignored for already Rejected application.");
        }
    }
}
