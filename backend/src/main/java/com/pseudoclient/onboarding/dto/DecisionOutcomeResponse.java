package com.pseudoclient.onboarding.dto;

import com.pseudoclient.onboarding.decision.DecisionMessages;
import com.pseudoclient.onboarding.decision.DecisionRecord;
import com.pseudoclient.onboarding.decision.RuleOutcome;
import com.pseudoclient.onboarding.repository.InMemorySubmittedApplicationStore.SubmittedApplicationState;

import java.util.List;

public record DecisionOutcomeResponse(
        String applicationReference,
        String applicationStatus,
        String evaluationState,
        String corporateCustomerIdentifier,
        String decisionTimestamp,
        DecisionRecord decision,
        String uiMessage,
        String backendMessage
) {
    public static DecisionOutcomeResponse from(SubmittedApplicationState state) {
        return from(state, null, null);
    }

    public static DecisionOutcomeResponse from(SubmittedApplicationState state,
                                               String failureUiMessage,
                                               String failureBackendMessage) {
        DecisionRecord record = state.decisionRecord();
        if (record == null) {
            boolean failed = failureUiMessage != null || failureBackendMessage != null;
            return new DecisionOutcomeResponse(
                    state.applicationReference(),
                    state.status(),
                    failed ? "Failed" : "Evaluating",
                    null,
                    null,
                    null,
                    failureUiMessage,
                    failureBackendMessage
            );
        }
        if (DecisionRecord.OUTCOME_REJECTED.equals(record.decisionOutcome())) {
            List<RuleOutcome> failedOutcomes = DecisionMessages.failedOutcomes(record.ruleOutcomes());
            return new DecisionOutcomeResponse(
                    state.applicationReference(),
                    state.status(),
                    "Completed",
                    null,
                    record.decisionTimestamp(),
                    record,
                    DecisionMessages.rejectedUiForFailedCount(failedOutcomes.size()),
                    DecisionMessages.rejectedBackendForFailed(failedOutcomes)
            );
        }
        return new DecisionOutcomeResponse(
                state.applicationReference(),
                state.status(),
                "Completed",
                record.corporateCustomerIdentifier(),
                record.decisionTimestamp(),
                record,
                DecisionMessages.ACTIVE_ACCOUNT_UI,
                null
        );
    }
}
