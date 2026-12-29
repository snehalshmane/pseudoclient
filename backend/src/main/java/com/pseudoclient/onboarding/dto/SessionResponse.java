package com.pseudoclient.onboarding.dto;

import com.pseudoclient.onboarding.domain.AuthorisedRepresentative;
import com.pseudoclient.onboarding.domain.BankingProfileConsent;
import com.pseudoclient.onboarding.domain.BeneficialOwner;
import com.pseudoclient.onboarding.domain.CorporateEntity;
import com.pseudoclient.onboarding.domain.DocumentType;
import com.pseudoclient.onboarding.domain.OnboardingSession;
import com.pseudoclient.onboarding.domain.SeniorManagingOfficial;
import com.pseudoclient.onboarding.domain.SessionStatus;
import com.pseudoclient.onboarding.domain.UploadedDocument;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record SessionResponse(
        String sessionId,
        int currentStage,
        SessionStatus status,
        boolean readOnly,
        CorporateEntity corporateEntity,
        AuthorisedRepresentative representative,
        boolean noNaturalPersonHolds25Percent,
        List<BeneficialOwner> beneficialOwners,
        BigDecimal combinedOwnershipPercentage,
        SeniorManagingOfficial seniorManagingOfficial,
        BankingProfileConsent bankingProfile,
        Map<DocumentType, UploadedDocument> documents,
        String applicationReference,
        Instant submittedAt
) {
    public static SessionResponse from(OnboardingSession session) {
        return new SessionResponse(
                session.getSessionId(),
                session.getCurrentStage(),
                session.getStatus(),
                session.isSubmitted(),
                session.getCorporateEntity(),
                session.getRepresentative(),
                session.isNoNaturalPersonHolds25Percent(),
                List.copyOf(session.getBeneficialOwners()),
                session.combinedOwnership(),
                session.getSeniorManagingOfficial(),
                session.getBankingProfile(),
                Map.copyOf(session.getDocuments()),
                session.getApplicationReference(),
                session.getSubmittedAt()
        );
    }
}
