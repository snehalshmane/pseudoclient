package com.pseudoclient.onboarding.decision;

import com.pseudoclient.onboarding.decision.BankPolicyReferenceDataService.PolicyReferenceDataUnavailableException;
import com.pseudoclient.onboarding.decision.BankPolicyReferenceDataService.PolicyReferenceLists;
import com.pseudoclient.onboarding.decision.rules.CompletenessAndDocumentsRule;
import com.pseudoclient.onboarding.decision.rules.EuIncorporationDomicileRule;
import com.pseudoclient.onboarding.decision.rules.NoPepRule;
import com.pseudoclient.onboarding.decision.rules.PermittedIndustrySectorRule;
import com.pseudoclient.onboarding.decision.rules.PermittedTransactionGeographiesRule;
import com.pseudoclient.onboarding.decision.rules.TurnoverCeilingRule;
import com.pseudoclient.onboarding.domain.DocumentType;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Banking;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Corporate;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Document;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Official;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Owner;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Representative;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class DecisionTestFixtures {

    private DecisionTestFixtures() {
    }

    public static List<String> defaultEuStates() {
        return List.of("Austria", "Belgium", "France", "Germany", "Netherlands");
    }

    public static PolicyReferenceLists defaultLists() {
        return new PolicyReferenceLists(defaultEuStates(), List.of(), List.of());
    }

    public static BankPolicyEvaluator defaultEvaluator(PolicyReferenceLists lists) {
        return new BankPolicyEvaluator(sixRules(), referenceService(lists));
    }

    public static BankPolicyReferenceDataService referenceService(PolicyReferenceLists lists) {
        return new BankPolicyReferenceDataService(null) {
            @Override
            public PolicyReferenceLists loadRequiredLists() {
                if (lists == null) {
                    throw new PolicyReferenceDataUnavailableException();
                }
                return lists;
            }
        };
    }

    public static List<BankPolicyRule> sixRules() {
        return List.of(
                new CompletenessAndDocumentsRule(),
                new PermittedTransactionGeographiesRule(),
                new PermittedIndustrySectorRule(),
                new TurnoverCeilingRule(),
                new NoPepRule(),
                new EuIncorporationDomicileRule()
        );
    }

    public static SubmittedSnapshot passingSnapshot(String applicationReference, String sessionId) {
        Corporate corporate = new Corporate(
                "Nordic Freight Holdings B.V.", null, "Besloten Vennootschap (B.V.)", "Netherlands",
                "KVK 90000123", null, "NL800000001B01", "Herengracht 250", "1016 BV",
                "Amsterdam", "Netherlands", "49.41 — Freight transport by road (NACE Rev. 2.1)");
        Representative representative = new Representative(
                "Clara Lindholm", "Managing Director", LocalDate.of(1984, 6, 14), "German",
                "Keizersgracht 400", "1016 GC", "Amsterdam", "Netherlands",
                "c.lindholm@nordicfreight.example", "+31 20 555 0148");
        List<Owner> owners = List.of(
                owner("bo-1", "Henrik Lindholm", "60.00", "No"),
                owner("bo-2", "Sofia Weber", "30.00", "No"));
        Banking banking = new Banking(
                new BigDecimal("12500000.00"), List.of("Netherlands", "Germany", "France", "Belgium"),
                "Commercial road freight revenue within the European Union.", true, true);
        Map<DocumentType, Document> documents = new EnumMap<>(DocumentType.class);
        documents.put(DocumentType.CERTIFICATE_OF_INCORPORATION, document(DocumentType.CERTIFICATE_OF_INCORPORATION, true));
        documents.put(DocumentType.IDENTITY_DOCUMENT, document(DocumentType.IDENTITY_DOCUMENT, true));

        return new SubmittedSnapshot(
                applicationReference, sessionId, Instant.parse("2026-12-29T15:00:00Z"),
                corporate, representative, false, owners, null, banking, documents);
    }

    public static Owner owner(String id, String name, String percentage, String pep) {
        return new Owner(id, name, LocalDate.of(1978, 3, 22), "Dutch", "Netherlands",
                new BigDecimal(percentage), pep);
    }

    public static Official official(String pep) {
        return new Official("Jan de Vries", LocalDate.of(1975, 5, 10), "Dutch", "Netherlands",
                "Chief Executive Officer", pep);
    }

    public static Document document(DocumentType type, boolean verified) {
        return new Document(type, type.name().toLowerCase() + ".pdf", "stored-" + type.name(), 2048L, verified);
    }

    public static SubmittedSnapshot withCorporate(SubmittedSnapshot base, Corporate corporate) {
        return copy(base, corporate, base.representative(), base.noNaturalPersonHolds25Percent(),
                base.beneficialOwners(), base.seniorManagingOfficial(), base.banking(), base.documents());
    }

    public static SubmittedSnapshot withBanking(SubmittedSnapshot base, Banking banking) {
        return copy(base, base.corporate(), base.representative(), base.noNaturalPersonHolds25Percent(),
                base.beneficialOwners(), base.seniorManagingOfficial(), banking, base.documents());
    }

    public static SubmittedSnapshot withOwnership(SubmittedSnapshot base, boolean alternative,
                                                  List<Owner> owners, Official official) {
        return copy(base, base.corporate(), base.representative(), alternative, owners, official,
                base.banking(), base.documents());
    }

    public static SubmittedSnapshot withDocuments(SubmittedSnapshot base, Map<DocumentType, Document> documents) {
        return copy(base, base.corporate(), base.representative(), base.noNaturalPersonHolds25Percent(),
                base.beneficialOwners(), base.seniorManagingOfficial(), base.banking(), documents);
    }

    private static SubmittedSnapshot copy(SubmittedSnapshot base, Corporate corporate,
                                          Representative representative, boolean alternative,
                                          List<Owner> owners, Official official,
                                          Banking banking, Map<DocumentType, Document> documents) {
        return new SubmittedSnapshot(base.applicationReference(), base.sessionId(), base.submittedAt(),
                corporate, representative, alternative, owners, official, banking, documents);
    }

    public static RuleOutcome outcomeFor(List<RuleOutcome> outcomes, String ruleId) {
        return outcomes.stream()
                .filter(outcome -> outcome.ruleIdentifier().equals(ruleId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing outcome for " + ruleId));
    }

    public static Map<DocumentType, Document> mutableDocuments(SubmittedSnapshot snapshot) {
        return new EnumMap<>(snapshot.documents());
    }
}
