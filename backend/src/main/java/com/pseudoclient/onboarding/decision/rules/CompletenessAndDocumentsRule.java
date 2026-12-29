package com.pseudoclient.onboarding.decision.rules;

import com.pseudoclient.onboarding.decision.BankPolicyReferenceDataService.PolicyReferenceLists;
import com.pseudoclient.onboarding.decision.BankPolicyRule;
import com.pseudoclient.onboarding.decision.RuleOutcome;
import com.pseudoclient.onboarding.domain.DocumentType;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Banking;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Corporate;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Document;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Official;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Owner;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Representative;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class CompletenessAndDocumentsRule implements BankPolicyRule {

    @Override
    public String ruleIdentifier() {
        return "POL-06";
    }

    @Override
    public String ruleName() {
        return "Completeness and verified documents";
    }

    @Override
    public String policyThresholdOrReferenceList() {
        return "Mandatory fields, stage four GDPR acknowledgements, and both mandatory verified stage five documents";
    }

    @Override
    public RuleOutcome evaluate(SubmittedSnapshot snapshot, PolicyReferenceLists referenceData) {
        List<String> missing = new ArrayList<>();
        checkCorporate(snapshot.corporate(), missing);
        checkRepresentative(snapshot.representative(), missing);
        checkOwnership(snapshot, missing);
        checkBanking(snapshot.banking(), missing);
        checkDocuments(snapshot.documents(), missing);
        return missing.isEmpty() ? pass() : fail("Missing or incomplete requirements: " + String.join("; ", missing) + ".");
    }

    private static void checkCorporate(Corporate corporate, List<String> missing) {
        if (corporate == null) {
            missing.add("Corporate entity details");
            return;
        }
        requireText(missing, "Legal name", corporate.legalName());
        requireText(missing, "Legal form", corporate.legalForm());
        requireText(missing, "Country of incorporation", corporate.countryOfIncorporation());
        requireText(missing, "Company registration number", corporate.companyRegistrationNumber());
        requireText(missing, "EU VAT or TIN", corporate.vatNumber());
        requireText(missing, "Registered office street address", corporate.registeredStreetAddress());
        requireText(missing, "Registered office postal code", corporate.registeredPostalCode());
        requireText(missing, "Registered office city", corporate.registeredCity());
        requireText(missing, "Registered office country", corporate.registeredCountry());
        requireText(missing, "Industry classification (NACE code)", corporate.naceCode());
    }

    private static void checkRepresentative(Representative representative, List<String> missing) {
        if (representative == null) {
            missing.add("Authorised representative details");
            return;
        }
        requireText(missing, "Authorised representative full legal name", representative.fullLegalName());
        requireText(missing, "Authorised representative role or title", representative.roleOrTitle());
        requirePresent(missing, "Authorised representative date of birth", representative.dateOfBirth());
        requireText(missing, "Authorised representative nationality", representative.nationality());
        requireText(missing, "Authorised representative street address", representative.streetAddress());
        requireText(missing, "Authorised representative postal code", representative.postalCode());
        requireText(missing, "Authorised representative city", representative.city());
        requireText(missing, "Authorised representative country", representative.country());
        requireText(missing, "Authorised representative work email address", representative.workEmail());
        requireText(missing, "Authorised representative telephone number", representative.telephoneNumber());
    }

    private static void checkOwnership(SubmittedSnapshot snapshot, List<String> missing) {
        if (snapshot.noNaturalPersonHolds25Percent()) {
            Official official = snapshot.seniorManagingOfficial();
            if (official == null) {
                missing.add("Senior managing official details");
                return;
            }
            requireText(missing, "Senior managing official full legal name", official.fullLegalName());
            requirePresent(missing, "Senior managing official date of birth", official.dateOfBirth());
            requireText(missing, "Senior managing official nationality", official.nationality());
            requireText(missing, "Senior managing official country of residence", official.countryOfResidence());
            requireText(missing, "Senior managing official role or position", official.roleOrPosition());
            requireText(missing, "Senior managing official PEP declaration", official.pepDeclaration());
            return;
        }

        List<Owner> owners = snapshot.beneficialOwners();
        if (owners.isEmpty()) {
            missing.add("At least one beneficial owner declaration");
            return;
        }
        if (owners.size() > 10) {
            missing.add("Beneficial owner count not exceeding 10");
        }
        for (int index = 0; index < owners.size(); index++) {
            Owner owner = owners.get(index);
            String prefix = "Beneficial owner " + (index + 1) + " ";
            requireText(missing, prefix + "full legal name", owner.fullLegalName());
            requirePresent(missing, prefix + "date of birth", owner.dateOfBirth());
            requireText(missing, prefix + "nationality", owner.nationality());
            requireText(missing, prefix + "country of residence", owner.countryOfResidence());
            requirePresent(missing, prefix + "ownership percentage", owner.ownershipPercentage());
            requireText(missing, prefix + "PEP declaration", owner.pepDeclaration());
        }
    }

    private static void checkBanking(Banking banking, List<String> missing) {
        if (banking == null) {
            missing.add("Banking profile details");
            return;
        }
        requirePresent(missing, "Expected annual turnover", banking.expectedAnnualTurnover());
        if (banking.primaryTransactionCountries().isEmpty()) {
            missing.add("At least one primary transaction country");
        }
        requireText(missing, "Source of funds", banking.sourceOfFunds());
        if (!banking.privacyNoticeAcknowledged()) {
            missing.add("Privacy notice acknowledgement");
        }
        if (!banking.dataProcessingConsent()) {
            missing.add("Data processing consent");
        }
    }

    private static void checkDocuments(Map<DocumentType, Document> documents, List<String> missing) {
        checkVerifiedDocument(documents, DocumentType.CERTIFICATE_OF_INCORPORATION,
                "Certificate of incorporation", missing);
        checkVerifiedDocument(documents, DocumentType.IDENTITY_DOCUMENT,
                "Identity document for beneficial owner or authorised signatory", missing);
    }

    private static void checkVerifiedDocument(Map<DocumentType, Document> documents, DocumentType type,
                                              String label, List<String> missing) {
        Document document = documents.get(type);
        if (document == null) {
            missing.add(label + " document");
        } else if (!document.verified()) {
            missing.add(label + " document verification");
        }
    }

    private static void requireText(List<String> missing, String label, String value) {
        if (value == null || value.isBlank()) {
            missing.add(label);
        }
    }

    private static void requirePresent(List<String> missing, String label, Object value) {
        if (value == null) {
            missing.add(label);
        }
    }
}
