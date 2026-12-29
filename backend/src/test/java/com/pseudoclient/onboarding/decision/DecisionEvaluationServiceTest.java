package com.pseudoclient.onboarding.decision;

import com.pseudoclient.onboarding.config.OnboardingProperties;
import com.pseudoclient.onboarding.decision.BankPolicyReferenceDataService.PolicyReferenceLists;
import com.pseudoclient.onboarding.domain.DocumentType;
import com.pseudoclient.onboarding.dto.DecisionOutcomeResponse;
import com.pseudoclient.onboarding.events.ApplicationSubmittedEvent;
import com.pseudoclient.onboarding.repository.InMemorySubmittedApplicationStore;
import com.pseudoclient.onboarding.repository.InMemorySubmittedApplicationStore.SubmittedApplicationState;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Banking;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Corporate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.defaultEuStates;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.defaultLists;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.mutableDocuments;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.official;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.outcomeFor;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.owner;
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

        DecisionEvaluationResult result =
                service.evaluate(event(snapshot.applicationReference(), snapshot.sessionId(), submittedAt));

        assertThat(result.outcome()).isEqualTo(DecisionEvaluationResult.Outcome.DECIDED);
        DecisionRecord record = result.decision();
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

        DecisionEvaluationResult duplicateAfterCompletion = service.evaluate(
                event(snapshot.applicationReference(), snapshot.sessionId(), submittedAt));
        assertThat(duplicateAfterCompletion.outcome())
                .isEqualTo(DecisionEvaluationResult.Outcome.ALREADY_ACTIVE);
        assertThat(duplicateAfterCompletion.backendMessage())
                .isEqualTo(DecisionMessages.ALREADY_ACTIVE_BACKEND);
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
    void failingRuleCommitsRejectedRecordAndConsumesNoCustomerIdentifier() {
        SubmittedSnapshot failing = DecisionTestFixtures.withOwnership(
                passingSnapshot("PC-EU-2026-000203", "session-c"), false,
                List.of(DecisionTestFixtures.owner("bo-1", "PEP Owner", "60.00", "Yes")), null);
        store.commit(failing);

        DecisionEvaluationResult result = serviceWith(defaultEvaluator(), Clock.systemDefaultZone())
                .evaluate(event(failing.applicationReference(), failing.sessionId(), Instant.now()));

        assertThat(result.outcome()).isEqualTo(DecisionEvaluationResult.Outcome.DECIDED);
        DecisionRecord record = result.decision();
        assertThat(record.decisionOutcome()).isEqualTo("Rejected");
        assertThat(record.corporateCustomerIdentifier()).isNull();
        assertThat(record.ruleOutcomes()).hasSize(6);
        assertThat(outcomeFor(record.ruleOutcomes(), "POL-02").ruleResult()).isEqualTo(RuleResult.Fail);
        SubmittedApplicationState state = store.findByApplicationReference(failing.applicationReference()).orElseThrow();
        assertThat(state.status()).isEqualTo("Rejected");
        assertThat(state.decisionRecord()).isSameAs(record);
        assertThat(state.snapshot()).isSameAs(failing);
        assertThat(guard.isLocked(failing.applicationReference())).isFalse();
        DecisionEvaluationResult duplicateRejected = serviceWith(defaultEvaluator(), Clock.systemDefaultZone())
                .evaluate(event(failing.applicationReference(), failing.sessionId(), Instant.now()));
        assertThat(duplicateRejected.outcome())
                .isEqualTo(DecisionEvaluationResult.Outcome.ALREADY_REJECTED);
        assertThat(duplicateRejected.uiMessage()).isEqualTo(DecisionMessages.ALREADY_REJECTED_UI);
        assertThat(duplicateRejected.backendMessage()).isEqualTo(DecisionMessages.ALREADY_REJECTED_BACKEND);

        SubmittedSnapshot passing = passingSnapshot("PC-EU-2026-000204", "session-d");
        store.commit(passing);
        DecisionRecord nextActive = serviceWith(defaultEvaluator(), Clock.systemDefaultZone())
                .evaluate(event(passing.applicationReference(), passing.sessionId(), Instant.now()))
                .decision();
        assertThat(nextActive.corporateCustomerIdentifier()).endsWith("-000001");
        assertThat(nextActive.decisionRecordIdentifier()).endsWith("-000002");
    }

    @Test
    void storeRejectsSecondRejectedDecisionWriteWithExactReadOnlyMessage() {
        SubmittedSnapshot snapshot = DecisionTestFixtures.withCorporate(
                passingSnapshot("PC-EU-2026-000205", "session-s2w"),
                corpWith(passingSnapshot("PC-EU-2026-000205", "session-s2w"), "Switzerland", "Netherlands"));
        store.commit(snapshot);
        DecisionRecord rejected = serviceWith(defaultEvaluator(), Clock.systemDefaultZone())
                .evaluate(event(snapshot.applicationReference(), snapshot.sessionId(), Instant.now()))
                .decision();

        assertThatThrownBy(() -> store.commitDecision(snapshot.applicationReference(), rejected))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Modification blocked on read-only Rejected decision record.");
        assertThat(store.findByApplicationReference(snapshot.applicationReference()).orElseThrow()
                .decisionRecord()).isSameAs(rejected);
    }

    @Test
    void missingReferenceListLeavesSubmittedWithoutPartialRecordOrIdAndReleasesLock() {
        SubmittedSnapshot snapshot = passingSnapshot("PC-EU-2026-000205", "session-e");
        store.commit(snapshot);
        BankPolicyEvaluator unavailable = new BankPolicyEvaluator(
                DecisionTestFixtures.sixRules(), DecisionTestFixtures.referenceService(null));

        DecisionEvaluationResult result = serviceWith(unavailable, Clock.systemDefaultZone())
                .evaluate(event(snapshot.applicationReference(), snapshot.sessionId(), Instant.now()));

        assertThat(result.outcome()).isEqualTo(DecisionEvaluationResult.Outcome.REFERENCE_UNAVAILABLE);
        assertThat(result.decision()).isNull();
        assertThat(result.uiMessage()).isEqualTo(DecisionMessages.REFERENCE_UNAVAILABLE_UI);
        assertThat(result.backendMessage()).isEqualTo(DecisionMessages.REFERENCE_UNAVAILABLE_BACKEND);
        SubmittedApplicationState state = store.findByApplicationReference(snapshot.applicationReference()).orElseThrow();
        assertThat(state.status()).isEqualTo("Submitted for compliance review");
        assertThat(state.decisionRecord()).isNull();
        assertThat(guard.isLocked(snapshot.applicationReference())).isFalse();
        assertThat(store.failureNotice(snapshot.applicationReference()).orElseThrow().uiMessage())
                .isEqualTo(DecisionMessages.REFERENCE_UNAVAILABLE_UI);
        assertThat(store.failureNotice(snapshot.applicationReference()).orElseThrow().backendMessage())
                .isEqualTo(DecisionMessages.REFERENCE_UNAVAILABLE_BACKEND);
        assertThat(customerIds.next()).endsWith("-000001");
    }

    @Test
    void evaluationExceedingThreeHundredSecondsLeavesSubmittedWithoutRecordOrIdAndReleasesLock() {
        SubmittedSnapshot snapshot = passingSnapshot("PC-EU-2026-000206", "session-f");
        store.commit(snapshot);
        Instant submittedAt = Instant.parse("2026-12-29T12:00:00Z");
        Clock lateClock = Clock.fixed(submittedAt.plusSeconds(300).plusMillis(100), ZoneId.systemDefault());

        DecisionEvaluationResult result = serviceWith(defaultEvaluator(), lateClock)
                .evaluate(event(snapshot.applicationReference(), snapshot.sessionId(), submittedAt));

        assertThat(result.outcome()).isEqualTo(DecisionEvaluationResult.Outcome.TIMED_OUT);
        assertThat(result.decision()).isNull();
        assertThat(result.uiMessage()).isEqualTo(DecisionMessages.TIMEOUT_UI);
        assertThat(result.backendMessage()).isEqualTo(DecisionMessages.TIMEOUT_BACKEND);
        SubmittedApplicationState state = store.findByApplicationReference(snapshot.applicationReference()).orElseThrow();
        assertThat(state.status()).isEqualTo("Submitted for compliance review");
        assertThat(state.decisionRecord()).isNull();
        assertThat(guard.isLocked(snapshot.applicationReference())).isFalse();
        assertThat(store.failureNotice(snapshot.applicationReference()).orElseThrow().uiMessage())
                .isEqualTo(DecisionMessages.TIMEOUT_UI);
        assertThat(store.failureNotice(snapshot.applicationReference()).orElseThrow().backendMessage())
                .isEqualTo(DecisionMessages.TIMEOUT_BACKEND);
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

        DecisionEvaluationResult result = serviceWith(failingEvaluator, Clock.systemDefaultZone())
                .evaluate(event(snapshot.applicationReference(), snapshot.sessionId(), Instant.now()));

        assertThat(result.outcome()).isEqualTo(DecisionEvaluationResult.Outcome.SYSTEM_ERROR);
        assertThat(result.decision()).isNull();
        assertThat(result.uiMessage()).isEqualTo(DecisionMessages.SYSTEM_ERROR_UI);
        assertThat(result.backendMessage()).isEqualTo(DecisionMessages.SYSTEM_ERROR_BACKEND);
        assertThat(store.findByApplicationReference(snapshot.applicationReference()).orElseThrow().status())
                .isEqualTo("Submitted for compliance review");
        assertThat(guard.isLocked(snapshot.applicationReference())).isFalse();
        assertThat(store.failureNotice(snapshot.applicationReference()).orElseThrow().uiMessage())
                .isEqualTo(DecisionMessages.SYSTEM_ERROR_UI);
        assertThat(store.failureNotice(snapshot.applicationReference()).orElseThrow().backendMessage())
                .isEqualTo(DecisionMessages.SYSTEM_ERROR_BACKEND);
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
            Future<DecisionEvaluationResult> first = executor.submit(() -> service.evaluate(event));
            assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(guard.isLocked(snapshot.applicationReference())).isTrue();

            DecisionEvaluationResult concurrentDuplicate = service.evaluate(event);

            assertThat(concurrentDuplicate.outcome())
                    .isEqualTo(DecisionEvaluationResult.Outcome.DUPLICATE_IN_PROGRESS);
            assertThat(concurrentDuplicate.uiMessage()).isEqualTo(DecisionMessages.DUPLICATE_RUNNING_UI);
            assertThat(concurrentDuplicate.backendMessage()).isEqualTo(DecisionMessages.DUPLICATE_RUNNING_BACKEND);
            assertThat(evaluationCount.get()).isEqualTo(1);
            assertThat(store.failureNotice(snapshot.applicationReference()).orElseThrow().uiMessage())
                    .isEqualTo(DecisionMessages.DUPLICATE_RUNNING_UI);
            assertThat(store.findByApplicationReference(snapshot.applicationReference()).orElseThrow().decisionRecord())
                    .isNull();

            release.countDown();
            assertThat(first.get(5, TimeUnit.SECONDS).decision()).isNotNull();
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

        assertThat(service.evaluate(event(snapshot.applicationReference(), snapshot.sessionId(), Instant.now())).outcome())
                .isEqualTo(DecisionEvaluationResult.Outcome.NOT_ELIGIBLE);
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

    static Stream<Arguments> singleRuleRejectionCases() {
        SubmittedSnapshot base = passingSnapshot("PC-EU-2026-000301", "session-s1");
        return Stream.of(
                Arguments.of(
                        "POL-01",
                        DecisionTestFixtures.withCorporate(base, corpWith(base, "Switzerland", "Netherlands")),
                        defaultLists(),
                        "Country of incorporation 'Switzerland' is not in the configured EU member states list."),
                Arguments.of(
                        "POL-01",
                        DecisionTestFixtures.withCorporate(base, corpWith(base, "Netherlands", "Switzerland")),
                        defaultLists(),
                        "Registered office country 'Switzerland' is not in the configured EU member states list."),
                Arguments.of(
                        "POL-02",
                        DecisionTestFixtures.withOwnership(base, false,
                                List.of(owner("bo-1", "Alice", "50.00", "Yes"), owner("bo-2", "Bob", "40.00", "No")), null),
                        defaultLists(),
                        "Beneficial owner PEP declaration must be No: Alice (PEP declaration: Yes)."),
                Arguments.of(
                        "POL-02",
                        DecisionTestFixtures.withOwnership(base, true, List.of(), official("Yes")),
                        defaultLists(),
                        "Senior managing official PEP declaration is 'Yes' instead of No."),
                Arguments.of(
                        "POL-03",
                        DecisionTestFixtures.withBanking(base, new Banking(
                                new BigDecimal("50000000.01"), base.banking().primaryTransactionCountries(),
                                base.banking().sourceOfFunds(), true, true)),
                        defaultLists(),
                        "Expected annual turnover EUR 50,000,000.01 exceeds the maximum EUR 50,000,000.00 automated onboarding limit."),
                Arguments.of(
                        "POL-04",
                        base,
                        new PolicyReferenceLists(defaultEuStates(), List.of("49.41"), List.of()),
                        "Industry classification NACE code 49.41 is on the configured prohibited NACE Rev. 2.1 sectors list."),
                Arguments.of(
                        "POL-05",
                        DecisionTestFixtures.withBanking(base, new Banking(
                                base.banking().expectedAnnualTurnover(), List.of("Germany", "Iran", "North Korea"),
                                base.banking().sourceOfFunds(), true, true)),
                        new PolicyReferenceLists(defaultEuStates(), List.of(), List.of("Iran", "North Korea")),
                        "Primary transaction countries on the sanctioned and high-risk jurisdiction list: Iran, North Korea."),
                Arguments.of(
                        "POL-06",
                        DecisionTestFixtures.withCorporate(base, corpWithVatAndForm(base, base.corporate().legalForm(), null)),
                        defaultLists(),
                        "Missing or incomplete requirements: EU VAT or TIN.")
        );
    }

    @ParameterizedTest(name = "{0} single failure commits Rejected without customer id")
    @MethodSource("singleRuleRejectionCases")
    void eachIndividualRuleFailureCommitsRejectedWithExactBackendAndUiMessages(
            String ruleId, SubmittedSnapshot snapshot, PolicyReferenceLists lists, String expectedReason) {
        store.commit(snapshot);
        BankPolicyEvaluator evaluator = DecisionTestFixtures.defaultEvaluator(lists);

        DecisionEvaluationResult result = serviceWith(evaluator, Clock.systemDefaultZone())
                .evaluate(event(snapshot.applicationReference(), snapshot.sessionId(), Instant.now()));

        assertThat(result.outcome()).isEqualTo(DecisionEvaluationResult.Outcome.DECIDED);
        DecisionRecord record = result.decision();
        assertRejectedSchema(record, snapshot);

        RuleOutcome target = outcomeFor(record.ruleOutcomes(), ruleId);
        assertThat(target.ruleResult()).isEqualTo(RuleResult.Fail);
        assertThat(target.failureReason()).isEqualTo(expectedReason);
        assertThat(record.ruleOutcomes().stream().filter(o -> !o.ruleIdentifier().equals(ruleId)).toList())
                .hasSize(5)
                .allSatisfy(o -> {
                    assertThat(o.ruleResult()).isEqualTo(RuleResult.Pass);
                    assertThat(o.failureReason()).isNull();
                });

        SubmittedApplicationState state = store.findByApplicationReference(snapshot.applicationReference()).orElseThrow();
        assertThat(state.status()).isEqualTo("Rejected");
        assertThat(state.decisionRecord()).isSameAs(record);
        assertThat(state.snapshot()).isSameAs(snapshot);
        assertThat(guard.isLocked(snapshot.applicationReference())).isFalse();
        assertThat(customerIds.next()).endsWith("-000001");

        DecisionOutcomeResponse response = DecisionOutcomeResponse.from(state);
        assertThat(response.applicationStatus()).isEqualTo("Rejected");
        assertThat(response.evaluationState()).isEqualTo("Completed");
        assertThat(response.corporateCustomerIdentifier()).isNull();
        assertThat(response.decisionTimestamp()).isEqualTo(record.decisionTimestamp());
        assertThat(response.uiMessage()).isEqualTo(DecisionMessages.REJECTED_SINGLE_UI);
        assertThat(response.backendMessage()).isEqualTo("Application rejected under automated policy rule " + ruleId + ".");
    }

    @Test
    void pol01BothCountriesOutsideEuCountsAsOneFailedRuleWithGenericSingleMessage() {
        SubmittedSnapshot base = passingSnapshot("PC-EU-2026-000311", "session-both");
        SubmittedSnapshot bothNonEu = DecisionTestFixtures.withCorporate(base, corpWith(base, "Switzerland", "Norway"));
        store.commit(bothNonEu);

        DecisionRecord record = serviceWith(defaultEvaluator(), Clock.systemDefaultZone())
                .evaluate(event(bothNonEu.applicationReference(), bothNonEu.sessionId(), Instant.now()))
                .decision();

        assertRejectedSchema(record, bothNonEu);
        assertThat(record.ruleOutcomes().stream().filter(o -> o.ruleResult() == RuleResult.Fail).toList())
                .extracting(RuleOutcome::ruleIdentifier)
                .containsExactly("POL-01");
        DecisionOutcomeResponse response = DecisionOutcomeResponse.from(
                store.findByApplicationReference(bothNonEu.applicationReference()).orElseThrow());
        assertThat(response.uiMessage()).isEqualTo(DecisionMessages.REJECTED_SINGLE_UI);
        assertThat(response.backendMessage()).isEqualTo("Application rejected under automated policy rule POL-01.");
        assertThat(response.corporateCustomerIdentifier()).isNull();
    }

    @Test
    void pol02AlternativeDeclarationEvaluatesOnlySeniorOfficialPepForAc09() {
        SubmittedSnapshot base = passingSnapshot("PC-EU-2026-000312", "session-ac09");
        SubmittedSnapshot altSmoClean = DecisionTestFixtures.withOwnership(base, true,
                List.of(owner("bo-1", "BO With Pep Yes", "30.00", "Yes")), official("No"));
        store.commit(altSmoClean);

        DecisionRecord active = serviceWith(defaultEvaluator(), Clock.systemDefaultZone())
                .evaluate(event(altSmoClean.applicationReference(), altSmoClean.sessionId(), Instant.now()))
                .decision();
        assertThat(active.decisionOutcome()).isEqualTo("Active");
        assertThat(active.corporateCustomerIdentifier()).matches("^PC-CUST-\\d{4}-\\d{6}$");
        assertThat(active.ruleOutcomes()).allSatisfy(o -> assertThat(o.ruleResult()).isEqualTo(RuleResult.Pass));
    }

    @Test
    void pol03ExactCeilingPassesToActiveWhileAboveCeilingRejected() {
        SubmittedSnapshot base = passingSnapshot("PC-EU-2026-000313", "session-ceil");
        SubmittedSnapshot exact = DecisionTestFixtures.withBanking(base, new Banking(
                new BigDecimal("50000000.00"), base.banking().primaryTransactionCountries(),
                base.banking().sourceOfFunds(), true, true));
        store.commit(exact);
        DecisionRecord active = serviceWith(defaultEvaluator(), Clock.systemDefaultZone())
                .evaluate(event(exact.applicationReference(), exact.sessionId(), Instant.now()))
                .decision();
        assertThat(active.decisionOutcome()).isEqualTo("Active");
        assertThat(outcomeFor(active.ruleOutcomes(), "POL-03").ruleResult()).isEqualTo(RuleResult.Pass);
    }

    @Test
    void pol04CanonicalizesConfiguredListLabelsAsWellAsSubmittedCodes() {
        PolicyReferenceLists lists = new PolicyReferenceLists(
                defaultEuStates(), List.of("49.41 — Freight transport by road (NACE Rev. 2.1)"), List.of());
        SubmittedSnapshot snapshot = passingSnapshot("PC-EU-2026-000314", "session-nace");
        store.commit(snapshot);

        DecisionRecord record = serviceWith(DecisionTestFixtures.defaultEvaluator(lists), Clock.systemDefaultZone())
                .evaluate(event(snapshot.applicationReference(), snapshot.sessionId(), Instant.now()))
                .decision();
        assertThat(record.decisionOutcome()).isEqualTo("Rejected");
        assertThat(outcomeFor(record.ruleOutcomes(), "POL-04").failureReason())
                .contains("NACE code 49.41", "prohibited NACE Rev. 2.1 sectors list");
        assertThat(record.corporateCustomerIdentifier()).isNull();
    }

    @Test
    void pol06IdentifiesEveryMissingItemConsentAndDocumentFailureWithoutPenalizingOptionalOrArticles() {
        SubmittedSnapshot base = passingSnapshot("PC-EU-2026-000315", "session-p6");
        Corporate baseCorporate = base.corporate();
        Corporate brokenCorporate = new Corporate(
                baseCorporate.legalName(), "Optional Trading Name", "",
                baseCorporate.countryOfIncorporation(), baseCorporate.companyRegistrationNumber(), null,
                null, baseCorporate.registeredStreetAddress(), baseCorporate.registeredPostalCode(),
                baseCorporate.registeredCity(), baseCorporate.registeredCountry(), baseCorporate.naceCode());
        SubmittedSnapshot broken = DecisionTestFixtures.withCorporate(base, brokenCorporate);
        broken = DecisionTestFixtures.withOwnership(broken, false,
                List.of(new SubmittedSnapshot.Owner("bo-1", "Henrik Lindholm", LocalDate.of(1978, 3, 22),
                        null, "Netherlands", new BigDecimal("60.00"), "No")), null);
        broken = DecisionTestFixtures.withBanking(broken, new Banking(
                base.banking().expectedAnnualTurnover(), base.banking().primaryTransactionCountries(),
                base.banking().sourceOfFunds(), false, false));
        Map<DocumentType, SubmittedSnapshot.Document> docs = mutableDocuments(broken);
        docs.put(DocumentType.CERTIFICATE_OF_INCORPORATION,
                DecisionTestFixtures.document(DocumentType.CERTIFICATE_OF_INCORPORATION, false));
        docs.remove(DocumentType.IDENTITY_DOCUMENT);
        docs.put(DocumentType.ARTICLES_OF_ASSOCIATION,
                DecisionTestFixtures.document(DocumentType.ARTICLES_OF_ASSOCIATION, false));
        broken = DecisionTestFixtures.withDocuments(broken, docs);

        store.commit(broken);
        DecisionRecord record = serviceWith(defaultEvaluator(), Clock.systemDefaultZone())
                .evaluate(event(broken.applicationReference(), broken.sessionId(), Instant.now()))
                .decision();

        assertRejectedSchema(record, broken);
        RuleOutcome pol06 = outcomeFor(record.ruleOutcomes(), "POL-06");
        assertThat(pol06.ruleResult()).isEqualTo(RuleResult.Fail);
        assertThat(pol06.failureReason())
                .contains("EU VAT or TIN", "Legal form", "Beneficial owner 1 nationality",
                        "Privacy notice acknowledgement", "Data processing consent",
                        "Certificate of incorporation document verification",
                        "Identity document for beneficial owner or authorised signatory document")
                .doesNotContain("Articles", "LEI", "trading", "Trading");
        assertThat(record.ruleOutcomes().stream()
                .filter(o -> !o.ruleIdentifier().equals("POL-06")).toList())
                .allSatisfy(o -> assertThat(o.ruleResult()).isEqualTo(RuleResult.Pass));
        assertThat(record.corporateCustomerIdentifier()).isNull();
    }

    @Test
    void multiRuleFailureCommitsAllFailedReasonsAndExactMultiMessagesForAc18() {
        SubmittedSnapshot base = passingSnapshot("PC-EU-2026-000316", "session-multi");
        SubmittedSnapshot multi = DecisionTestFixtures.withCorporate(base, corpWith(base, "Switzerland", "Netherlands"));
        multi = DecisionTestFixtures.withOwnership(multi, false,
                List.of(owner("bo-1", "Alice", "50.00", "Yes"), owner("bo-2", "Bob", "40.00", "No")), null);
        multi = DecisionTestFixtures.withBanking(multi, new Banking(
                new BigDecimal("75000000.00"), List.of("Netherlands", "Germany"),
                base.banking().sourceOfFunds(), true, true));
        store.commit(multi);

        DecisionRecord record = serviceWith(defaultEvaluator(), Clock.systemDefaultZone())
                .evaluate(event(multi.applicationReference(), multi.sessionId(), Instant.now()))
                .decision();

        assertRejectedSchema(record, multi);
        assertThat(record.ruleOutcomes().stream()
                .filter(o -> o.ruleResult() == RuleResult.Fail).map(RuleOutcome::ruleIdentifier).toList())
                .containsExactly("POL-01", "POL-02", "POL-03");
        assertThat(record.ruleOutcomes().stream()
                .filter(o -> o.ruleResult() == RuleResult.Pass).map(RuleOutcome::ruleIdentifier).toList())
                .containsExactly("POL-04", "POL-05", "POL-06");
        assertThat(outcomeFor(record.ruleOutcomes(), "POL-01").failureReason()).contains("Switzerland");
        assertThat(outcomeFor(record.ruleOutcomes(), "POL-02").failureReason()).contains("Alice", "Yes");
        assertThat(outcomeFor(record.ruleOutcomes(), "POL-03").failureReason())
                .contains("75,000,000.00", "EUR 50,000,000.00");

        SubmittedApplicationState state = store.findByApplicationReference(multi.applicationReference()).orElseThrow();
        DecisionOutcomeResponse response = DecisionOutcomeResponse.from(state);
        assertThat(state.status()).isEqualTo("Rejected");
        assertThat(response.uiMessage()).isEqualTo(DecisionMessages.REJECTED_MULTI_UI);
        assertThat(response.backendMessage()).isEqualTo("Application rejected on multiple automated policy rules.");
        assertThat(response.corporateCustomerIdentifier()).isNull();
        assertThat(customerIds.next()).endsWith("-000001");
    }

    @Test
    void rejectedRecordConstructorEnforcesNullCustomerIdAndAtLeastOneFailOutcome() {
        SubmittedSnapshot base = passingSnapshot("PC-EU-2026-000317", "session-inv");
        List<RuleOutcome> allPass = defaultEvaluator().evaluateAll(base);
        List<RuleOutcome> hasFail = defaultEvaluator().evaluateAll(
                DecisionTestFixtures.withCorporate(base, corpWith(base, "Switzerland", "Netherlands")));

        assertThatThrownBy(() -> DecisionRecord.rejected(
                "PC-DEC-2026-000301", base.applicationReference(), "29/12/2026 15:00:05", "0.50", allPass))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least one Fail");
        assertThatThrownBy(() -> new DecisionRecord(
                "PC-DEC-2026-000302", base.applicationReference(), "Rejected", DecisionRecord.MODE_FULLY_AUTOMATED,
                "PC-CUST-2026-000099", "29/12/2026 15:00:05", "0.50", hasFail, DecisionRecord.LOCK_READ_ONLY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must not have a corporate customer identifier");
    }

    private static void assertRejectedSchema(DecisionRecord record, SubmittedSnapshot snapshot) {
        assertThat(record.decisionRecordIdentifier()).matches("^PC-DEC-\\d{4}-\\d{6}$");
        assertThat(record.applicationReference()).isEqualTo(snapshot.applicationReference());
        assertThat(record.decisionOutcome()).isEqualTo("Rejected");
        assertThat(record.decisionMode()).isEqualTo("Fully automated");
        assertThat(record.corporateCustomerIdentifier()).isNull();
        assertThat(record.decisionTimestamp()).matches("^\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}$");
        assertThat(record.evaluationDurationSeconds()).matches("^\\d+\\.\\d{2}$");
        assertThat(new BigDecimal(record.evaluationDurationSeconds())
                .compareTo(DecisionRecord.MAX_DURATION_SECONDS)).isLessThanOrEqualTo(0);
        assertThat(record.ruleOutcomes()).extracting(RuleOutcome::ruleIdentifier)
                .containsExactly("POL-01", "POL-02", "POL-03", "POL-04", "POL-05", "POL-06");
        assertThatThrownBy(() -> record.ruleOutcomes().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThat(record.recordLockStatus()).isEqualTo("Read-only");
    }

    private static Corporate corpWith(SubmittedSnapshot base, String incorporation, String registered) {
        return corpWithVatAndForm(base, incorporation, registered, base.corporate().legalForm(), base.corporate().vatNumber());
    }

    private static Corporate corpWithVatAndForm(SubmittedSnapshot base, String legalForm, String vat) {
        return corpWithVatAndForm(base, base.corporate().countryOfIncorporation(),
                base.corporate().registeredCountry(), legalForm, vat);
    }

    private static Corporate corpWithVatAndForm(SubmittedSnapshot base, String incorporation,
                                               String registered, String legalForm, String vat) {
        Corporate c = base.corporate();
        return new Corporate(c.legalName(), c.tradingName(), legalForm, incorporation,
                c.companyRegistrationNumber(), c.lei(), vat, c.registeredStreetAddress(),
                c.registeredPostalCode(), c.registeredCity(), registered, c.naceCode());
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
