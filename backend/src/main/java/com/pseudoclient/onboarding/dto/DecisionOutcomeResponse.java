package com.pseudoclient.onboarding.dto;

import com.pseudoclient.onboarding.decision.DecisionRecord;
import com.pseudoclient.onboarding.repository.InMemorySubmittedApplicationStore.SubmittedApplicationState;

public record DecisionOutcomeResponse(
        String applicationReference,
        String applicationStatus,
        String evaluationState,
        String corporateCustomerIdentifier,
        String decisionTimestamp,
        DecisionRecord decision
) {
    public static DecisionOutcomeResponse from(SubmittedApplicationState state) {
        DecisionRecord record = state.decisionRecord();
        return new DecisionOutcomeResponse(
                state.applicationReference(),
                state.status(),
                record == null ? "Evaluating" : "Completed",
                record == null ? null : record.corporateCustomerIdentifier(),
                record == null ? null : record.decisionTimestamp(),
                record
        );
    }
}
