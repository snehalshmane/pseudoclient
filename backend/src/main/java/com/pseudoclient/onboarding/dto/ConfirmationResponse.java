package com.pseudoclient.onboarding.dto;

public record ConfirmationResponse(
        String applicationReference,
        String applicationStatus,
        String submittedTimestamp,
        boolean readOnly,
        String corporateEntitySummary,
        String authorisedRepresentativeSummary,
        String beneficialOwnershipSummary,
        String expectedAnnualTurnoverSummary,
        String gdprAcknowledgementsSummary,
        String supportingDocumentsSummary
) {
}
