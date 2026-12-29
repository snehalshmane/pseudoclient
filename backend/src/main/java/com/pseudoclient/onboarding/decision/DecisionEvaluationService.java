package com.pseudoclient.onboarding.decision;

import com.pseudoclient.onboarding.config.OnboardingProperties;
import com.pseudoclient.onboarding.decision.BankPolicyReferenceDataService.PolicyReferenceDataUnavailableException;
import com.pseudoclient.onboarding.decision.DecisionEvaluationResult.Outcome;
import com.pseudoclient.onboarding.events.ApplicationSubmittedEvent;
import com.pseudoclient.onboarding.repository.InMemorySubmittedApplicationStore;
import com.pseudoclient.onboarding.repository.InMemorySubmittedApplicationStore.SubmittedApplicationState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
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
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class DecisionEvaluationService implements DisposableBean {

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
    private final ExecutorService workerExecutor;

    @Autowired
    public DecisionEvaluationService(InMemorySubmittedApplicationStore submittedStore,
                                     DecisionConcurrencyGuard concurrencyGuard,
                                     BankPolicyEvaluator policyEvaluator,
                                     DecisionRecordIdGenerator recordIdGenerator,
                                     CorporateCustomerIdGenerator customerIdGenerator,
                                     OnboardingProperties properties) {
        this(submittedStore, concurrencyGuard, policyEvaluator, recordIdGenerator, customerIdGenerator,
                properties, Clock.systemDefaultZone(), defaultWorkerExecutor());
    }

    public DecisionEvaluationService(InMemorySubmittedApplicationStore submittedStore,
                                     DecisionConcurrencyGuard concurrencyGuard,
                                     BankPolicyEvaluator policyEvaluator,
                                     DecisionRecordIdGenerator recordIdGenerator,
                                     CorporateCustomerIdGenerator customerIdGenerator,
                                     OnboardingProperties properties,
                                     Clock clock) {
        this(submittedStore, concurrencyGuard, policyEvaluator, recordIdGenerator, customerIdGenerator,
                properties, clock, defaultWorkerExecutor());
    }

    public DecisionEvaluationService(InMemorySubmittedApplicationStore submittedStore,
                                     DecisionConcurrencyGuard concurrencyGuard,
                                     BankPolicyEvaluator policyEvaluator,
                                     DecisionRecordIdGenerator recordIdGenerator,
                                     CorporateCustomerIdGenerator customerIdGenerator,
                                     OnboardingProperties properties,
                                     Clock clock,
                                     ExecutorService workerExecutor) {
        this.submittedStore = submittedStore;
        this.concurrencyGuard = concurrencyGuard;
        this.policyEvaluator = policyEvaluator;
        this.recordIdGenerator = recordIdGenerator;
        this.customerIdGenerator = customerIdGenerator;
        this.properties = properties;
        this.clock = clock;
        this.workerExecutor = workerExecutor;
    }

    public DecisionEvaluationResult evaluate(ApplicationSubmittedEvent event) {
        if (event == null || !ApplicationSubmittedEvent.REQUIRED_INCOMING_STATUS.equals(event.incomingStatus())) {
            return notEligible();
        }
        String applicationReference = event.applicationReference();
        Optional<SubmittedApplicationState> initial = submittedStore.findByApplicationReference(applicationReference);
        if (initial.isEmpty()) {
            return notEligible();
        }
        DecisionEvaluationResult alreadyDecided = alreadyDecidedResult(initial.get());
        if (alreadyDecided != null) {
            return alreadyDecided;
        }

        if (!concurrencyGuard.tryAcquire(applicationReference)) {
            log.warn(DecisionMessages.DUPLICATE_RUNNING_BACKEND);
            submittedStore.recordFailureNotice(applicationReference,
                    DecisionMessages.DUPLICATE_RUNNING_UI,
                    DecisionMessages.DUPLICATE_RUNNING_BACKEND);
            return DecisionEvaluationResult.of(
                    Outcome.DUPLICATE_IN_PROGRESS,
                    DecisionMessages.DUPLICATE_RUNNING_UI,
                    DecisionMessages.DUPLICATE_RUNNING_BACKEND);
        }
        try {
            return runEvaluation(event);
        } finally {
            concurrencyGuard.release(applicationReference);
        }
    }

    private DecisionEvaluationResult runEvaluation(ApplicationSubmittedEvent event) {
        String applicationReference = event.applicationReference();
        try {
            Optional<SubmittedApplicationState> current = submittedStore.findByApplicationReference(applicationReference);
            if (current.isEmpty()) {
                return notEligible();
            }
            SubmittedApplicationState state = current.get();
            DecisionEvaluationResult alreadyDecided = alreadyDecidedResult(state);
            if (alreadyDecided != null) {
                return alreadyDecided;
            }

            long timeoutMillis = effectiveTimeoutMillis();
            long elapsedMillis = elapsedMillis(event.triggeredAt());
            if (elapsedMillis > timeoutMillis) {
                return handleTimeout(applicationReference);
            }

            submittedStore.clearFailureNotice(applicationReference);
            long remainingMillis = Math.max(1L, timeoutMillis - elapsedMillis);
            Future<List<RuleOutcome>> future;
            try {
                future = workerExecutor.submit(() -> policyEvaluator.evaluateAll(state.snapshot()));
            } catch (RejectedExecutionException ex) {
                return handleSystemError(applicationReference, ex);
            }

            List<RuleOutcome> outcomes;
            try {
                outcomes = future.get(remainingMillis, TimeUnit.MILLISECONDS);
            } catch (TimeoutException ex) {
                future.cancel(true);
                return handleTimeout(applicationReference);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                future.cancel(true);
                return handleSystemError(applicationReference, ex);
            } catch (ExecutionException ex) {
                Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                if (cause instanceof PolicyReferenceDataUnavailableException) {
                    return handleReferenceUnavailable(applicationReference);
                }
                return handleSystemError(applicationReference, cause);
            }

            synchronized (submittedStore) {
                Optional<SubmittedApplicationState> latestOpt =
                        submittedStore.findByApplicationReference(applicationReference);
                if (latestOpt.isEmpty()) {
                    return notEligible();
                }
                SubmittedApplicationState latest = latestOpt.get();
                DecisionEvaluationResult latestAlreadyDecided = alreadyDecidedResult(latest);
                if (latestAlreadyDecided != null) {
                    return latestAlreadyDecided;
                }

                long completedElapsedMillis = elapsedMillis(event.triggeredAt());
                if (completedElapsedMillis > timeoutMillis) {
                    return handleTimeout(applicationReference);
                }

                boolean allPassed = policyEvaluator.allPassed(outcomes);
                List<RuleOutcome> failedOutcomes = DecisionMessages.failedOutcomes(outcomes);
                if (!allPassed && failedOutcomes.isEmpty()) {
                    return handleSystemError(applicationReference,
                            new IllegalStateException("Rule evaluation returned incomplete outcomes."));
                }

                String decisionRecordId = recordIdGenerator.next();
                String decisionTimestamp = TIMESTAMP_FORMAT.format(
                        LocalDateTime.ofInstant(Instant.now(clock), ZoneId.systemDefault()));
                DecisionRecord candidate = allPassed
                        ? DecisionRecord.active(
                                decisionRecordId,
                                applicationReference,
                                customerIdGenerator.next(),
                                decisionTimestamp,
                                formatDuration(completedElapsedMillis),
                                outcomes)
                        : DecisionRecord.rejected(
                                decisionRecordId,
                                applicationReference,
                                decisionTimestamp,
                                formatDuration(completedElapsedMillis),
                                outcomes);

                DecisionRecord committed = submittedStore
                        .commitDecision(applicationReference, candidate)
                        .decisionRecord();
                String uiMessage = allPassed
                        ? DecisionMessages.ACTIVE_ACCOUNT_UI
                        : DecisionMessages.rejectedUiForFailedCount(failedOutcomes.size());
                String backendMessage = allPassed
                        ? null
                        : DecisionMessages.rejectedBackendForFailed(failedOutcomes);
                if (backendMessage != null) {
                    log.info(backendMessage);
                }
                return DecisionEvaluationResult.decided(committed, uiMessage, backendMessage);
            }
        } catch (PolicyReferenceDataUnavailableException ex) {
            return handleReferenceUnavailable(applicationReference);
        } catch (Exception ex) {
            return handleSystemError(applicationReference, ex);
        }
    }

    private DecisionEvaluationResult handleTimeout(String applicationReference) {
        submittedStore.recordFailureNotice(applicationReference,
                DecisionMessages.TIMEOUT_UI, DecisionMessages.TIMEOUT_BACKEND);
        log.warn(DecisionMessages.TIMEOUT_BACKEND);
        return DecisionEvaluationResult.of(
                Outcome.TIMED_OUT, DecisionMessages.TIMEOUT_UI, DecisionMessages.TIMEOUT_BACKEND);
    }

    private DecisionEvaluationResult handleSystemError(String applicationReference, Throwable cause) {
        submittedStore.recordFailureNotice(applicationReference,
                DecisionMessages.SYSTEM_ERROR_UI, DecisionMessages.SYSTEM_ERROR_BACKEND);
        log.error(DecisionMessages.SYSTEM_ERROR_BACKEND, cause);
        return DecisionEvaluationResult.of(
                Outcome.SYSTEM_ERROR, DecisionMessages.SYSTEM_ERROR_UI, DecisionMessages.SYSTEM_ERROR_BACKEND);
    }

    private DecisionEvaluationResult handleReferenceUnavailable(String applicationReference) {
        submittedStore.recordFailureNotice(applicationReference,
                DecisionMessages.REFERENCE_UNAVAILABLE_UI, DecisionMessages.REFERENCE_UNAVAILABLE_BACKEND);
        log.warn(DecisionMessages.REFERENCE_UNAVAILABLE_BACKEND);
        return DecisionEvaluationResult.of(
                Outcome.REFERENCE_UNAVAILABLE,
                DecisionMessages.REFERENCE_UNAVAILABLE_UI,
                DecisionMessages.REFERENCE_UNAVAILABLE_BACKEND);
    }

    private static DecisionEvaluationResult alreadyDecidedResult(SubmittedApplicationState state) {
        boolean active = DecisionRecord.OUTCOME_ACTIVE.equals(state.status())
                || (state.decisionRecord() != null
                    && DecisionRecord.OUTCOME_ACTIVE.equals(state.decisionRecord().decisionOutcome()));
        boolean rejected = DecisionRecord.OUTCOME_REJECTED.equals(state.status())
                || (state.decisionRecord() != null
                    && DecisionRecord.OUTCOME_REJECTED.equals(state.decisionRecord().decisionOutcome()));
        if (state.decisionRecord() != null || active || rejected) {
            if (active) {
                log.info(DecisionMessages.ALREADY_ACTIVE_BACKEND);
                return DecisionEvaluationResult.of(
                        Outcome.ALREADY_ACTIVE,
                        DecisionMessages.ALREADY_ACTIVE_UI,
                        DecisionMessages.ALREADY_ACTIVE_BACKEND);
            }
            if (rejected) {
                log.info(DecisionMessages.ALREADY_REJECTED_BACKEND);
                return DecisionEvaluationResult.of(
                        Outcome.ALREADY_REJECTED,
                        DecisionMessages.ALREADY_REJECTED_UI,
                        DecisionMessages.ALREADY_REJECTED_BACKEND);
            }
        }
        return null;
    }

    private static DecisionEvaluationResult notEligible() {
        return DecisionEvaluationResult.of(Outcome.NOT_ELIGIBLE, null, null);
    }

    private long effectiveTimeoutMillis() {
        long configuredMillis = properties.decision().timeoutSeconds() * 1000L;
        return Math.min(configuredMillis, MAX_DURATION_MILLIS);
    }

    private long elapsedMillis(Instant startedAt) {
        return Math.max(0L, Duration.between(startedAt, Instant.now(clock)).toMillis());
    }

    private static String formatDuration(long elapsedMillis) {
        long cappedMillis = Math.min(elapsedMillis, MAX_DURATION_MILLIS);
        long hundredths = cappedMillis / 10L;
        return String.format(java.util.Locale.ROOT, "%d.%02d", hundredths / 100L, hundredths % 100L);
    }

    private static ExecutorService defaultWorkerExecutor() {
        AtomicInteger counter = new AtomicInteger();
        return Executors.newCachedThreadPool(task -> {
            Thread thread = new Thread(task, "decision-rule-worker-" + counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
    }

    @Override
    public void destroy() {
        workerExecutor.shutdownNow();
    }
}
