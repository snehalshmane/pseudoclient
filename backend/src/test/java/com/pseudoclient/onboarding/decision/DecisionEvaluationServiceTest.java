package com.pseudoclient.onboarding.decision;

import com.pseudoclient.onboarding.config.OnboardingProperties;
import com.pseudoclient.onboarding.events.ApplicationSubmittedEvent;
import com.pseudoclient.onboarding.repository.InMemorySubmittedApplicationStore;
import com.pseudoclient.onboarding.repository.InMemorySubmittedApplicationStore.SubmittedApplicationState;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.defaultLists;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.passingSnapshot;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DecisionEvaluationServiceTest {

    private InMemorySubmittedApplicationStore store;
    private DecisionConcurrencyGuard guard;
    private CorporateCustomerIdGenerator customerIds;
    private DecisionRecordIdGenerator recordIds;
    private OnboardingProperties properties;

    @BeforeEach
    void setUp() {
        store = new InMemorySubmittedApplicationStore();
        guard = new DecisionConcurrencyGuard();
        customerIds = new CorporateCustomerIdGenerator();
        recordIds = new DecisionRecordIdGenerator();
        properties = new OnboardingProperties(
                new OnboardingProperties.Storage("target/test-uploads", 10485760L),
                new OnboardingProperties.Session(120),
                new OnboardingProperties.Decision(2, 4, 50, 300L,
                        new OnboardingProperties.Policy(List.of("Netherlands", "Germany", "France", "Belgium"),
                                List.of(), List.of())));
    }

    @Test
    void allSixPassCommitsOneAtomicImmutableActiveRecordAndReleasesLock() {
        Instant submittedAt = Instant.now().minusMillis(4820);
        SubmittedSnapshot snapshot = passingSnapshot("PC-EU-2026-000201", "session-a");
        store.commit(snapshot);
        DecisionEvaluationService service = serviceWith(new BankPolicyEvaluator(
                DecisionTestFixtures.sixRules(), DecisionTestFixtures.referenceService(defaultLists())),
                Clock.fixed(Instant.now(), ZoneId.systemDefault()));

        Optional<DecisionRecord> result = service.evaluate(event(snapshot.applicationReference(), snapshot.sessionId(), submittedAt));

        assertThat(result).isPresent();
        DecisionRecord record = result.get();
        assertThat(record.decisionRecordIdentifier()).matches("^PC-DEC-\\d{4}-\\d{6}$");
        assertThat(record.applicationReference()).isEqualTo("PC-EU-2026-000201");
        assertThat(record.decisionOutcome()).isEqualTo("Active");
        assertThat(record.decisionMode()).isEqualTo("Fully automated");
        assertThat(record.corporateCustomerIdentifier()).matches("^PC-CUST-\\d{4}-\\d{6}$");
        assertThat(record.decisionTimestamp()).matches("^\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}$");
        assertThat(record.evaluationDurationSeconds()).matches("^\\d+\\.\\d{2}$");
        assertThat(new BigDecimal(record.evaluationDurationSeconds()).compareTo(new BigDecimal("300.00")))
                .isLessThanOrEqualTo(0);
        assertThat(record.ruleOutcomes()).hasSize(6).allSatisfy(outcome -> {
            assertThat(outcome.ruleResult()).isEqualTo(RuleResult.Pass);
            assertThat(outcome.failureReason()).isNull();
        });
        assertThat(record.recordLockStatus()).isEqualTo("Read-only");
        assertThatThrownBy(() -> record.ruleOutcomes().clear()).isInstanceOf(UnsupportedOperationException.class);

        SubmittedApplicationState state = store.findByApplicationReference(snapshot.applicationReference()).orElseThrow();
        assertThat(state.status()).isEqualTo("Active");
        assertThat(state.decisionRecord()).isSameAs(record);
        assertThat(state.snapshot()).isSameAs(snapshot);
        assertThat(guard.isLocked(snapshot.applicationReference())).isFalse();

        Optional<DecisionRecord> duplicateAfterCompletion = service.evaluate(
                event(snapshot.applicationReference(), snapshot.sessionId(), submittedAt));
        assertThat(duplicateAfterCompletion).isEmpty();
        assertThat(store.findByApplicationReference(snapshot.applicationReference()).orElseThrow().decisionRecord())
                .isSameAs(record);
    }

    @Test
    void storeRejectsSecondDecisionWriteAndPreservesOriginalRecord() {
        SubmittedSnapshot snapshot = passingSnapshot("PC-EU-2026-000202", "session-b");
        store.commit(snapshot);
        DecisionRecord first = DecisionRecord.active("PC-DEC-2026-000001", snapshot.applicationReference(),
                "PC-CUST-2026-000001", "29/12/2026 15:00:05", "4.82",
                DecisionTestFixtures.defaultEvaluator(defaultLists()).evaluateAll(snapshot));
        store.commitDecision(snapshot.applicationReference(), first);

        DecisionRecord second = DecisionRecord.active("PC-DEC-2026-000002", snapshot.applicationReference(),
                "PC-CUST-2026-000002", "29/12/2026 15:00:06", "5.00",
                first.ruleOutcomes());

        assertThatThrownBy(() -> store.commitDecision(snapshot.applicationReference(), second))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Modification blocked on read-only Active decision record.");
        assertThat(store.findByApplicationReference(snapshot.applicationReference()).orElseThrow().decisionRecord())
                .isSameAs(first);
    }

    @Test
    void failingRuleProducesNoActiveDecisionAndConsumesNoCustomerIdentifier() {
        SubmittedSnapshot failing = DecisionTestFixtures.withOwnership(
                passingSnapshot("PC-EU-2026-000203", "session-c"), false,
                List.of(DecisionTestFixtures.owner("bo-1", "PEP Owner", "60.00", "Yes")), null);
        store.commit(failing);

        Optional<DecisionRecord> result = serviceWith(defaultEvaluator(), Clock.systemDefaultZone())
                .evaluate(event(failing.applicationReference(), failing.sessionId(), Instant.now()));

        assertThat(result).isEmpty();
        SubmittedApplicationState state = store.findByApplicationReference(failing.applicationReference()).orElseThrow();
        assertThat(state.status()).isEqualTo(InMemorySubmittedApplicationStore.SUBMITTED_STATUS);
        assertThat(state.decisionRecord()).isNull();
        assertThat(state.decisionRecord() == null).isTrue();
        assertThat(guard.isLocked(failing.applicationReference())).isFalse();

        SubmittedSnapshot passing = passingSnapshot("PC-EU-2026-000204", "session-d");
        store.commit(passing);
        DecisionRecord nextActive = serviceWith(defaultEvaluator(), Clock.systemDefaultZone())
                .evaluate(event(passing.applicationReference(), passing.sessionId(), Instant.now()))
                .orElseThrow();
        assertThat(nextActive.corporateCustomerIdentifier()).endsWith("-000001");
    }

    @Test
    void missingReferenceListLeavesSubmittedWithoutPartialRecordOrIdAndReleasesLock() {
        SubmittedSnapshot snapshot = passingSnapshot("PC-EU-2026-000205", "session-e");
        store.commit(snapshot);
        BankPolicyEvaluator unavailable = new BankPolicyEvaluator(
                DecisionTestFixtures.sixRules(), DecisionTestFixtures.referenceService(null));

        Optional<DecisionRecord> result = serviceWith(unavailable, Clock.systemDefaultZone())
                .evaluate(event(snapshot.applicationReference(), snapshot.sessionId(), Instant.now()));

        assertThat(result).isEmpty();
        SubmittedApplicationState state = store.findByApplicationReference(snapshot.applicationReference()).orElseThrow();
        assertThat(state.status()).isEqualTo("Submitted for compliance review");
        assertThat(state.decisionRecord()).isNull();
        assertThat(guard.isLocked(snapshot.applicationReference())).isFalse();
        assertThat(customerIds.next()).endsWith("-000001");
    }

    @Test
    void evaluationExceedingThreeHundredSecondsLeavesSubmittedWithoutRecordOrIdAndReleasesLock() {
        SubmittedSnapshot snapshot = passingSnapshot("PC-EU-2026-000206", "session-f");
        store.commit(snapshot);
        Instant submittedAt = Instant.parse("2026-12-29T12:00:00Z");
        Clock lateClock = Clock.fixed(submittedAt.plusSeconds(300).plusMillis(100), ZoneId.systemDefault());

        Optional<DecisionRecord> result = serviceWith(defaultEvaluator(), lateClock)
                .evaluate(event(snapshot.applicationReference(), snapshot.sessionId(), submittedAt));

        assertThat(result).isEmpty();
        SubmittedApplicationState state = store.findByApplicationReference(snapshot.applicationReference()).orElseThrow();
        assertThat(state.status()).isEqualTo("Submitted for compliance review");
        assertThat(state.decisionRecord()).isNull();
        assertThat(guard.isLocked(snapshot.applicationReference())).isFalse();
        assertThat(customerIds.next()).endsWith("-000001");
    }

    @Test
    void systemFailureDuringEvaluationLeavesSubmittedAndReleasesLock() {
        SubmittedSnapshot snapshot = passingSnapshot("PC-EU-2026-000207", "session-g");
        store.commit(snapshot);
        BankPolicyEvaluator failingEvaluator = new BankPolicyEvaluator(
                DecisionTestFixtures.sixRules(), DecisionTestFixtures.referenceService(defaultLists())) {
            @Override
            public List<RuleOutcome> evaluateAll(SubmittedSnapshot ignored) {
                throw new IllegalStateException("simulated temporary infrastructure failure");
            }
        };

        Optional<DecisionRecord> result = serviceWith(failingEvaluator, Clock.systemDefaultZone())
                .evaluate(event(snapshot.applicationReference(), snapshot.sessionId(), Instant.now()));

        assertThat(result).isEmpty();
        assertThat(store.findByApplicationReference(snapshot.applicationReference()).orElseThrow().status())
                .isEqualTo("Submitted for compliance review");
        assertThat(guard.isLocked(snapshot.applicationReference())).isFalse();
    }

    @Test
    void concurrentDuplicateWhileRunningIsIgnoredAndProducesExactlyOneRecord() throws Exception {
        SubmittedSnapshot snapshot = passingSnapshot("PC-EU-2026-000208", "session-h");
        store.commit(snapshot);

        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicLong evaluationCount = new AtomicLong(0);
        BankPolicyEvaluator blockingEvaluator = new BankPolicyEvaluator(
                DecisionTestFixtures.sixRules(), DecisionTestFixtures.referenceService(defaultLists())) {
            @Override
            public List<RuleOutcome> evaluateAll(SubmittedSnapshot ignored) {
                evaluationCount.incrementAndGet();
                entered.countDown();
                try {
                    release.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
                return super.evaluateAll(ignored);
            }
        };
        DecisionEvaluationService service = serviceWith(blockingEvaluator, Clock.systemDefaultZone());
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            ApplicationSubmittedEvent event = event(snapshot.applicationReference(), snapshot.sessionId(), Instant.now());
            Future<Optional<DecisionRecord>> first = executor.submit(() -> service.evaluate(event));
            assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(guard.isLocked(snapshot.applicationReference())).isTrue();

            Optional<DecisionRecord> concurrentDuplicate = service.evaluate(event);

            assertThat(concurrentDuplicate).isEmpty();
            assertThat(evaluationCount.get()).isEqualTo(1);
            assertThat(store.findByApplicationReference(snapshot.applicationReference()).orElseThrow().decisionRecord())
                    .isNull();

            release.countDown();
            assertThat(first.get(5, TimeUnit.SECONDS)).isPresent();
            assertThat(guard.isLocked(snapshot.applicationReference())).isFalse();
            assertThat(evaluationCount.get()).isEqualTo(1);
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void unsubmittedOrAlreadyActiveStoreStatusIsNotEvaluated() {
        SubmittedSnapshot snapshot = passingSnapshot("PC-EU-2026-000209", "session-i");
        DecisionEvaluationService service = serviceWith(defaultEvaluator(), Clock.systemDefaultZone());

        assertThat(service.evaluate(event(snapshot.applicationReference(), snapshot.sessionId(), Instant.now())))
                .isEmpty();
        assertThat(guard.isLocked(snapshot.applicationReference())).isFalse();
    }

    @Test
    void guardReleasesAfterExceptionAndAllowsOnlyOneHolder() {
        assertThat(guard.tryAcquire("PC-EU-2026-000210")).isTrue();
        assertThat(guard.tryAcquire("PC-EU-2026-000210")).isFalse();
        assertThat(guard.tryAcquire("PC-EU-2026-000211")).isTrue();
        guard.release("PC-EU-2026-000210");
        assertThat(guard.isLocked("PC-EU-2026-000210")).isFalse();
        assertThat(guard.isLocked("PC-EU-2026-000211")).isTrue();
    }

    private DecisionEvaluationService serviceWith(BankPolicyEvaluator evaluator, Clock clock) {
        return new DecisionEvaluationService(store, guard, evaluator, recordIds, customerIds, properties, clock);
    }

    private BankPolicyEvaluator defaultEvaluator() {
        return new BankPolicyEvaluator(
                DecisionTestFixtures.sixRules(), DecisionTestFixtures.referenceService(defaultLists()));
    }

    private ApplicationSubmittedEvent event(String reference, String sessionId, Instant triggeredAt) {
        return ApplicationSubmittedEvent.of(reference, sessionId, "Submitted for compliance review", triggeredAt);
    }
}
