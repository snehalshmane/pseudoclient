package com.pseudoclient.onboarding.decision;

import com.pseudoclient.onboarding.decision.BankPolicyReferenceDataService.PolicyReferenceDataUnavailableException;
import com.pseudoclient.onboarding.decision.BankPolicyReferenceDataService.PolicyReferenceLists;
import com.pseudoclient.onboarding.domain.DocumentType;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Banking;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Corporate;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.defaultEvaluator;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.defaultEuStates;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.defaultLists;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.mutableDocuments;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.official;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.outcomeFor;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.owner;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.passingSnapshot;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.withBanking;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.withCorporate;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.withDocuments;
import static com.pseudoclient.onboarding.decision.DecisionTestFixtures.withOwnership;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BankPolicyEvaluatorTest {

    private static final String REF = "PC-EU-2026-000101";
    private static final String SESSION = "session-1";

    @Test
    void allSixRulesPassWithOptionalFieldsAndArticlesOmitted() {
        SubmittedSnapshot snapshot = passingSnapshot(REF, SESSION);
        BankPolicyEvaluator evaluator = defaultEvaluator(defaultLists());

        List<RuleOutcome> outcomes = evaluator.evaluateAll(snapshot);

        assertThat(outcomes).extracting(RuleOutcome::ruleIdentifier)
                .containsExactly("POL-01", "POL-02", "POL-03", "POL-04", "POL-05", "POL-06");
        assertThat(outcomes).allSatisfy(outcome -> {
            assertThat(outcome.ruleResult()).isEqualTo(RuleResult.Pass);
            assertThat(outcome.failureReason()).isNull();
        });
        assertThat(outcomes.get(0).ruleName()).isEqualTo("EU incorporation and domicile");
        assertThat(outcomes.get(0).policyThresholdOrReferenceList()).isEqualTo("EU member states list");
        assertThat(outcomes.get(1).ruleName()).isEqualTo("No Politically Exposed Persons");
        assertThat(outcomes.get(1).policyThresholdOrReferenceList()).isEqualTo("PEP declaration equals No");
        assertThat(outcomes.get(2).ruleName()).isEqualTo("Turnover ceiling");
        assertThat(outcomes.get(2).policyThresholdOrReferenceList()).isEqualTo("Maximum EUR 50,000,000.00");
        assertThat(outcomes.get(3).ruleName()).isEqualTo("Permitted industry sector");
        assertThat(outcomes.get(3).policyThresholdOrReferenceList())
                .isEqualTo("Prohibited NACE Rev. 2.1 sectors list");
        assertThat(outcomes.get(4).ruleName()).isEqualTo("Permitted transaction geographies");
        assertThat(outcomes.get(4).policyThresholdOrReferenceList())
                .isEqualTo("Sanctioned and high-risk jurisdictions list");
        assertThat(outcomes.get(5).ruleName()).isEqualTo("Completeness and verified documents");
        assertThat(outcomes.get(5).policyThresholdOrReferenceList())
                .isEqualTo("Mandatory fields, stage four GDPR acknowledgements, and both mandatory verified stage five documents");
        assertThat(evaluator.allPassed(outcomes)).isTrue();
    }

    @Test
    void pol03PassesAtExactlyFiftyMillionAndFailsAboveItWithoutShortCircuiting() {
        BankPolicyEvaluator evaluator = defaultEvaluator(defaultLists());

        SubmittedSnapshot exact = withBanking(passingSnapshot(REF, SESSION),
                new Banking(new BigDecimal("50000000.00"), List.of("Germany"), "Freight revenue", true, true));
        assertThat(outcomeFor(evaluator.evaluateAll(exact), "POL-03").ruleResult()).isEqualTo(RuleResult.Pass);

        Corporate nonEu = copyCorporate(passingSnapshot(REF, SESSION), "United Kingdom", "United Kingdom");
        SubmittedSnapshot failing = withBanking(
                withCorporate(passingSnapshot(REF, SESSION), nonEu),
                new Banking(new BigDecimal("50000000.01"), List.of("Iran", "North Korea"),
                        "Freight revenue", true, true));
        failing = withOwnership(failing, false, List.of(
                owner("bo-1", "PEP Owner", "50.00", "Yes"),
                owner("bo-2", "Clean Owner", "40.00", "No")), null);

        List<RuleOutcome> outcomes = evaluator.evaluateAll(failing);

        assertThat(outcomes).hasSize(6);
        assertThat(outcomeFor(outcomes, "POL-01").ruleResult()).isEqualTo(RuleResult.Fail);
        assertThat(outcomeFor(outcomes, "POL-02").ruleResult()).isEqualTo(RuleResult.Fail);
        assertThat(outcomeFor(outcomes, "POL-03").ruleResult()).isEqualTo(RuleResult.Fail);
        assertThat(outcomeFor(outcomes, "POL-03").failureReason()).contains("EUR 50,000,000.00");
        assertThat(outcomeFor(outcomes, "POL-04").ruleResult()).isEqualTo(RuleResult.Pass);
        assertThat(outcomeFor(outcomes, "POL-05").ruleResult()).isEqualTo(RuleResult.Pass);
        assertThat(outcomeFor(outcomes, "POL-06").ruleResult()).isEqualTo(RuleResult.Pass);
        assertThat(evaluator.allPassed(outcomes)).isFalse();
    }

    @Test
    void pol01UsesOnlyConfiguredEuListForBothCountries() {
        BankPolicyEvaluator customEu = defaultEvaluator(
                new PolicyReferenceLists(List.of("Atlantis", "Elbonia"), List.of(), List.of()));
        SubmittedSnapshot snapshot = withCorporate(passingSnapshot(REF, SESSION),
                copyCorporate(passingSnapshot(REF, SESSION), "Atlantis", "Elbonia"));
        assertThat(outcomeFor(customEu.evaluateAll(snapshot), "POL-01").ruleResult()).isEqualTo(RuleResult.Pass);

        SubmittedSnapshot badRegistered = withCorporate(snapshot,
                copyCorporate(snapshot, "Atlantis", "Netherlands"));
        List<RuleOutcome> outcomes = customEu.evaluateAll(badRegistered);
        RuleOutcome pol01 = outcomeFor(outcomes, "POL-01");
        assertThat(pol01.ruleResult()).isEqualTo(RuleResult.Fail);
        assertThat(pol01.failureReason()).contains("Registered office country", "Netherlands");
        assertThat(pol01.failureReason()).doesNotContain("Country of incorporation '");
        assertThat(outcomeFor(outcomes, "POL-02").ruleResult()).isEqualTo(RuleResult.Pass);

        SubmittedSnapshot badIncorporation = withCorporate(snapshot,
                copyCorporate(snapshot, "Switzerland", "Elbonia"));
        RuleOutcome pol01Inc = outcomeFor(customEu.evaluateAll(badIncorporation), "POL-01");
        assertThat(pol01Inc.ruleResult()).isEqualTo(RuleResult.Fail);
        assertThat(pol01Inc.failureReason()).contains("Country of incorporation", "Switzerland");
    }

    @Test
    void pol02EvaluatesBeneficialOwnersUnlessAlternativeDeclarationSelected() {
        BankPolicyEvaluator evaluator = defaultEvaluator(defaultLists());
        SubmittedSnapshot base = passingSnapshot(REF, SESSION);

        SubmittedSnapshot onePep = withOwnership(base, false, List.of(
                owner("bo-1", "Alice", "50.00", "Yes"),
                owner("bo-2", "Bob", "40.00", "No")), null);
        RuleOutcome pol02 = outcomeFor(evaluator.evaluateAll(onePep), "POL-02");
        assertThat(pol02.ruleResult()).isEqualTo(RuleResult.Fail);
        assertThat(pol02.failureReason()).contains("Alice", "Yes");

        SubmittedSnapshot altPass = withOwnership(base, true,
                List.of(owner("bo-1", "Ignored BO", "60.00", "Yes")), official("No"));
        assertThat(outcomeFor(evaluator.evaluateAll(altPass), "POL-02").ruleResult()).isEqualTo(RuleResult.Pass);

        SubmittedSnapshot altEmptyBos = withOwnership(base, true, List.of(), official("No"));
        List<RuleOutcome> altOutcomes = evaluator.evaluateAll(altEmptyBos);
        assertThat(outcomeFor(altOutcomes, "POL-02").ruleResult()).isEqualTo(RuleResult.Pass);
        assertThat(outcomeFor(altOutcomes, "POL-06").ruleResult()).isEqualTo(RuleResult.Pass);

        SubmittedSnapshot altPepYes = withOwnership(base, true, List.of(), official("Yes"));
        assertThat(outcomeFor(evaluator.evaluateAll(altPepYes), "POL-02").ruleResult()).isEqualTo(RuleResult.Fail);
    }

    @Test
    void pol04ComparesCanonicalNaceCodesNotLabels() {
        SubmittedSnapshot snapshot = passingSnapshot(REF, SESSION);
        BankPolicyEvaluator prohibited = defaultEvaluator(
                new PolicyReferenceLists(defaultEuStates(), List.of("49.41"), List.of()));
        assertThat(outcomeFor(prohibited.evaluateAll(snapshot), "POL-04").ruleResult())
                .isEqualTo(RuleResult.Fail);

        BankPolicyEvaluator labelConfigured = defaultEvaluator(new PolicyReferenceLists(
                defaultEuStates(), List.of("49.41 — Freight transport by road (NACE Rev. 2.1)"), List.of()));
        assertThat(outcomeFor(labelConfigured.evaluateAll(snapshot), "POL-04").ruleResult())
                .isEqualTo(RuleResult.Fail);

        BankPolicyEvaluator otherCode = defaultEvaluator(
                new PolicyReferenceLists(defaultEuStates(), List.of("62.01"), List.of()));
        assertThat(outcomeFor(otherCode.evaluateAll(snapshot), "POL-04").ruleResult())
                .isEqualTo(RuleResult.Pass);
    }

    @Test
    void pol05RecordsAllViolatingCountriesAndUsesConfiguredList() {
        BankPolicyEvaluator evaluator = defaultEvaluator(new PolicyReferenceLists(
                defaultEuStates(), List.of(), List.of("Iran", "North Korea")));
        SubmittedSnapshot base = passingSnapshot(REF, SESSION);
        SubmittedSnapshot snapshot = withBanking(base, new Banking(
                base.banking().expectedAnnualTurnover(),
                List.of("Netherlands", "Iran", "Germany", "North Korea"),
                base.banking().sourceOfFunds(), true, true));

        RuleOutcome pol05 = outcomeFor(evaluator.evaluateAll(snapshot), "POL-05");
        assertThat(pol05.ruleResult()).isEqualTo(RuleResult.Fail);
        assertThat(pol05.failureReason()).contains("Iran", "North Korea");

        BankPolicyEvaluator emptyHighRisk = defaultEvaluator(defaultLists());
        assertThat(outcomeFor(emptyHighRisk.evaluateAll(snapshot), "POL-05").ruleResult())
                .isEqualTo(RuleResult.Pass);
    }

    @Test
    void pol06DetectsEachMissingMandatoryConsentOrUnverifiedDocumentButIgnoresOptionalItems() {
        BankPolicyEvaluator evaluator = defaultEvaluator(defaultLists());
        SubmittedSnapshot base = passingSnapshot(REF, SESSION);

        Corporate missingVat = new Corporate(
                base.corporate().legalName(), "Optional Trading Name", base.corporate().legalForm(),
                base.corporate().countryOfIncorporation(), base.corporate().companyRegistrationNumber(),
                "549300EXAMPLEDEMO032", "  ", base.corporate().registeredStreetAddress(),
                base.corporate().registeredPostalCode(), base.corporate().registeredCity(),
                base.corporate().registeredCountry(), base.corporate().naceCode());
        RuleOutcome missingVatOutcome = outcomeFor(evaluator.evaluateAll(withCorporate(base, missingVat)), "POL-06");
        assertThat(missingVatOutcome.ruleResult()).isEqualTo(RuleResult.Fail);
        assertThat(missingVatOutcome.failureReason()).contains("EU VAT or TIN");

        SubmittedSnapshot gdprMissing = withBanking(base, new Banking(
                base.banking().expectedAnnualTurnover(), base.banking().primaryTransactionCountries(),
                base.banking().sourceOfFunds(), false, true));
        assertThat(outcomeFor(evaluator.evaluateAll(gdprMissing), "POL-06").failureReason())
                .contains("Privacy notice acknowledgement");

        SubmittedSnapshot consentMissing = withBanking(base, new Banking(
                base.banking().expectedAnnualTurnover(), base.banking().primaryTransactionCountries(),
                base.banking().sourceOfFunds(), true, false));
        assertThat(outcomeFor(evaluator.evaluateAll(consentMissing), "POL-06").failureReason())
                .contains("Data processing consent");

        Map<DocumentType, com.pseudoclient.onboarding.repository.SubmittedSnapshot.Document> unverifiedCert =
                mutableDocuments(base);
        unverifiedCert.put(DocumentType.CERTIFICATE_OF_INCORPORATION,
                DecisionTestFixtures.document(DocumentType.CERTIFICATE_OF_INCORPORATION, false));
        RuleOutcome certOutcome = outcomeFor(evaluator.evaluateAll(withDocuments(base, unverifiedCert)), "POL-06");
        assertThat(certOutcome.ruleResult()).isEqualTo(RuleResult.Fail);
        assertThat(certOutcome.failureReason()).contains("Certificate of incorporation");

        Map<DocumentType, com.pseudoclient.onboarding.repository.SubmittedSnapshot.Document> missingId =
                mutableDocuments(base);
        missingId.remove(DocumentType.IDENTITY_DOCUMENT);
        assertThat(outcomeFor(evaluator.evaluateAll(withDocuments(base, missingId)), "POL-06").failureReason())
                .contains("Identity document");

        Map<DocumentType, com.pseudoclient.onboarding.repository.SubmittedSnapshot.Document> withArticles =
                mutableDocuments(base);
        withArticles.put(DocumentType.ARTICLES_OF_ASSOCIATION,
                DecisionTestFixtures.document(DocumentType.ARTICLES_OF_ASSOCIATION, false));
        assertThat(outcomeFor(evaluator.evaluateAll(withDocuments(base, withArticles)), "POL-06").ruleResult())
                .isEqualTo(RuleResult.Pass);
    }

    @Test
    void unavailableOrMissingPolicyListsAbortEvaluationAndExplicitEmptyListsAreAvailable() {
        SubmittedSnapshot snapshot = passingSnapshot(REF, SESSION);
        BankPolicyEvaluator missingLists = defaultEvaluator(null);
        assertThatThrownBy(() -> missingLists.evaluateAll(snapshot))
                .isInstanceOf(PolicyReferenceDataUnavailableException.class)
                .hasMessage("Bank policy reference list unavailable during evaluation.");

        var props = new com.pseudoclient.onboarding.config.OnboardingProperties(
                new com.pseudoclient.onboarding.config.OnboardingProperties.Storage("target/test-uploads", 10485760L),
                new com.pseudoclient.onboarding.config.OnboardingProperties.Session(120),
                new com.pseudoclient.onboarding.config.OnboardingProperties.Decision(null, null, null, 300L,
                        new com.pseudoclient.onboarding.config.OnboardingProperties.Policy(
                                defaultEuStates(), null, List.of())));
        assertThatThrownBy(() -> new BankPolicyReferenceDataService(props).loadRequiredLists())
                .isInstanceOf(PolicyReferenceDataUnavailableException.class)
                .hasMessage("Bank policy reference list unavailable during evaluation.");

        var emptyListsProps = new com.pseudoclient.onboarding.config.OnboardingProperties(
                new com.pseudoclient.onboarding.config.OnboardingProperties.Storage("target/test-uploads", 10485760L),
                new com.pseudoclient.onboarding.config.OnboardingProperties.Session(120),
                new com.pseudoclient.onboarding.config.OnboardingProperties.Decision(null, null, null, 300L,
                        new com.pseudoclient.onboarding.config.OnboardingProperties.Policy(
                                defaultEuStates(), List.of(), List.of())));
        PolicyReferenceLists loaded = new BankPolicyReferenceDataService(emptyListsProps).loadRequiredLists();
        assertThat(loaded.prohibitedNaceCodes()).isEmpty();
        assertThat(loaded.sanctionedHighRiskCountries()).isEmpty();
    }

    @Test
    void policyListsAndOutcomesAreImmutable() {
        PolicyReferenceLists lists = defaultLists();
        assertThatThrownBy(() -> lists.euMemberStates().add("Atlantis"))
                .isInstanceOf(UnsupportedOperationException.class);

        List<RuleOutcome> outcomes = defaultEvaluator(defaultLists()).evaluateAll(passingSnapshot(REF, SESSION));
        assertThatThrownBy(() -> outcomes.clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    private static Corporate copyCorporate(SubmittedSnapshot base, String incorporation, String registered) {
        Corporate c = base.corporate();
        return new Corporate(c.legalName(), c.tradingName(), c.legalForm(), incorporation,
                c.companyRegistrationNumber(), c.lei(), c.vatNumber(), c.registeredStreetAddress(),
                c.registeredPostalCode(), c.registeredCity(), registered, c.naceCode());
    }
}
