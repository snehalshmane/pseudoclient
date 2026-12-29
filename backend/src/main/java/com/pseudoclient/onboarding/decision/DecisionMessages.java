package com.pseudoclient.onboarding.decision;

import java.util.List;

public final class DecisionMessages {

    private DecisionMessages() {
    }

    public static final String EVALUATION_STARTED_UI = "Automated onboarding decision evaluation started.";

    public static final String ACTIVE_APPROVED_UI =
            "Your corporate client onboarding application has been approved and your account status is now Active.";
    public static final String ACTIVE_ACCOUNT_UI = "Your corporate client account is Active.";

    public static final String REJECTED_SINGLE_UI =
            "Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules.";
    public static final String REJECTED_MULTI_UI =
            "Your corporate client onboarding application has been rejected. Review the listed policy reasons.";
    public static final String REJECTED_MULTI_BACKEND =
            "Application rejected on multiple automated policy rules.";

    public static final String TIMEOUT_UI =
            "Automated onboarding decision evaluation exceeded the 5-minute time limit. Application remains Submitted for compliance review.";
    public static final String TIMEOUT_BACKEND =
            "Onboarding decision evaluation timed out after 300 seconds.";

    public static final String SYSTEM_ERROR_UI =
            "Automated onboarding decision evaluation failed due to a temporary system error. Application remains Submitted for compliance review.";
    public static final String SYSTEM_ERROR_BACKEND =
            "Onboarding decision evaluation failed due to system error.";

    public static final String REFERENCE_UNAVAILABLE_UI =
            "Required bank policy reference lists are unavailable. Application remains Submitted for compliance review.";
    public static final String REFERENCE_UNAVAILABLE_BACKEND =
            "Bank policy reference list unavailable during evaluation.";

    public static final String DUPLICATE_RUNNING_UI =
            "Onboarding decision evaluation is already in progress for the application.";
    public static final String DUPLICATE_RUNNING_BACKEND =
            "Duplicate concurrent onboarding decision trigger blocked.";

    public static final String ALREADY_ACTIVE_UI =
            "The onboarding application has already been decided as Active.";
    public static final String ALREADY_ACTIVE_BACKEND =
            "Decision trigger ignored for already Active application.";

    public static final String ALREADY_REJECTED_UI =
            "The onboarding application has already been decided as Rejected.";
    public static final String ALREADY_REJECTED_BACKEND =
            "Decision trigger ignored for already Rejected application.";

    public static final String READ_ONLY_UI =
            "Completed onboarding decision records are read-only and cannot be modified.";
    public static final String READ_ONLY_ACTIVE_BACKEND =
            "Modification blocked on read-only Active decision record.";
    public static final String READ_ONLY_REJECTED_BACKEND =
            "Modification blocked on read-only Rejected decision record.";

    public static String rejectedSingleBackend(String ruleIdentifier) {
        return "Application rejected under automated policy rule " + ruleIdentifier + ".";
    }

    public static String rejectedUiForFailedCount(int failedCount) {
        return failedCount > 1 ? REJECTED_MULTI_UI : REJECTED_SINGLE_UI;
    }

    public static String rejectedBackendForFailed(List<RuleOutcome> failedOutcomes) {
        if (failedOutcomes == null || failedOutcomes.isEmpty()) {
            return null;
        }
        return failedOutcomes.size() == 1
                ? rejectedSingleBackend(failedOutcomes.get(0).ruleIdentifier())
                : REJECTED_MULTI_BACKEND;
    }

    public static List<RuleOutcome> failedOutcomes(List<RuleOutcome> outcomes) {
        if (outcomes == null) {
            return List.of();
        }
        return outcomes.stream().filter(outcome -> outcome.ruleResult() == RuleResult.Fail).toList();
    }
}
