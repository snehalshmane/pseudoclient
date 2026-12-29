package com.pseudoclient.onboarding.repository;

import com.pseudoclient.onboarding.domain.AuthorisedRepresentative;
import com.pseudoclient.onboarding.domain.BankingProfileConsent;
import com.pseudoclient.onboarding.domain.BeneficialOwner;
import com.pseudoclient.onboarding.domain.CorporateEntity;
import com.pseudoclient.onboarding.domain.DocumentType;
import com.pseudoclient.onboarding.domain.OnboardingSession;
import com.pseudoclient.onboarding.domain.SeniorManagingOfficial;
import com.pseudoclient.onboarding.domain.UploadedDocument;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public record SubmittedSnapshot(
        String applicationReference,
        String sessionId,
        Instant submittedAt,
        Corporate corporate,
        Representative representative,
        boolean noNaturalPersonHolds25Percent,
        List<Owner> beneficialOwners,
        Official seniorManagingOfficial,
        Banking banking,
        Map<DocumentType, Document> documents
) {
    public SubmittedSnapshot {
        beneficialOwners = beneficialOwners == null ? List.of() : List.copyOf(beneficialOwners);
        if (documents == null || documents.isEmpty()) {
            documents = Map.of();
        } else {
            documents = Collections.unmodifiableMap(new EnumMap<>(documents));
        }
    }

    public static SubmittedSnapshot from(OnboardingSession session, String applicationReference, Instant submittedAt) {
        Map<DocumentType, Document> documentSnapshots = new EnumMap<>(DocumentType.class);
        for (Map.Entry<DocumentType, UploadedDocument> entry : session.getDocuments().entrySet()) {
            UploadedDocument doc = entry.getValue();
            if (doc != null) {
                documentSnapshots.put(entry.getKey(), new Document(
                        doc.getType(), doc.getOriginalFileName(), doc.getStoredFileName(),
                        doc.getSizeBytes(), doc.isVerified()));
            }
        }
        return new SubmittedSnapshot(
                applicationReference,
                session.getSessionId(),
                submittedAt,
                fromCorporate(session.getCorporateEntity()),
                fromRepresentative(session.getRepresentative()),
                session.isNoNaturalPersonHolds25Percent(),
                session.getBeneficialOwners().stream().map(SubmittedSnapshot::fromOwner).toList(),
                fromOfficial(session.getSeniorManagingOfficial()),
                fromBanking(session.getBankingProfile()),
                documentSnapshots
        );
    }

    private static Corporate fromCorporate(CorporateEntity entity) {
        if (entity == null) {
            return null;
        }
        return new Corporate(entity.getLegalName(), entity.getTradingName(), entity.getLegalForm(),
                entity.getCountryOfIncorporation(), entity.getCompanyRegistrationNumber(), entity.getLei(),
                entity.getVatNumber(), entity.getRegisteredStreetAddress(), entity.getRegisteredPostalCode(),
                entity.getRegisteredCity(), entity.getRegisteredCountry(), entity.getNaceCode());
    }

    private static Representative fromRepresentative(AuthorisedRepresentative rep) {
        if (rep == null) {
            return null;
        }
        return new Representative(rep.getFullLegalName(), rep.getRoleOrTitle(), rep.getDateOfBirth(),
                rep.getNationality(), rep.getStreetAddress(), rep.getPostalCode(), rep.getCity(),
                rep.getCountry(), rep.getWorkEmail(), rep.getTelephoneNumber());
    }

    private static Owner fromOwner(BeneficialOwner owner) {
        return new Owner(owner.getId(), owner.getFullLegalName(), owner.getDateOfBirth(),
                owner.getNationality(), owner.getCountryOfResidence(), owner.getOwnershipPercentage(),
                owner.getPepDeclaration());
    }

    private static Official fromOfficial(SeniorManagingOfficial official) {
        if (official == null) {
            return null;
        }
        return new Official(official.getFullLegalName(), official.getDateOfBirth(), official.getNationality(),
                official.getCountryOfResidence(), official.getRoleOrPosition(), official.getPepDeclaration());
    }

    private static Banking fromBanking(BankingProfileConsent banking) {
        if (banking == null) {
            return null;
        }
        return new Banking(banking.getExpectedAnnualTurnover(), banking.getPrimaryTransactionCountries(),
                banking.getSourceOfFunds(), banking.isPrivacyNoticeAcknowledged(), banking.isDataProcessingConsent());
    }

    public record Corporate(
            String legalName,
            String tradingName,
            String legalForm,
            String countryOfIncorporation,
            String companyRegistrationNumber,
            String lei,
            String vatNumber,
            String registeredStreetAddress,
            String registeredPostalCode,
            String registeredCity,
            String registeredCountry,
            String naceCode
    ) {
    }

    public record Representative(
            String fullLegalName,
            String roleOrTitle,
            LocalDate dateOfBirth,
            String nationality,
            String streetAddress,
            String postalCode,
            String city,
            String country,
            String workEmail,
            String telephoneNumber
    ) {
    }

    public record Owner(
            String id,
            String fullLegalName,
            LocalDate dateOfBirth,
            String nationality,
            String countryOfResidence,
            BigDecimal ownershipPercentage,
            String pepDeclaration
    ) {
    }

    public record Official(
            String fullLegalName,
            LocalDate dateOfBirth,
            String nationality,
            String countryOfResidence,
            String roleOrPosition,
            String pepDeclaration
    ) {
    }

    public record Banking(
            BigDecimal expectedAnnualTurnover,
            List<String> primaryTransactionCountries,
            String sourceOfFunds,
            boolean privacyNoticeAcknowledged,
            boolean dataProcessingConsent
    ) {
        public Banking {
            primaryTransactionCountries = primaryTransactionCountries == null
                    ? List.of() : List.copyOf(primaryTransactionCountries);
        }
    }

    public record Document(
            DocumentType type,
            String originalFileName,
            String storedFileName,
            long sizeBytes,
            boolean verified
    ) {
    }
}
