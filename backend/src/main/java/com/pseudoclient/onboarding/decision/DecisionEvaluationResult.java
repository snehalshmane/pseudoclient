package com.pseudoclient.onboarding.decision;

public record DecisionEvaluationResult(
        DecisionRecord decision,
        Outcome outcome,
        String uiMessage,
        String backendMessage
) {
    public enum Outcome {
        DECIDED,
        NOT_ELIGIBLE,
        TIMED_OUT,
        SYSTEM_ERROR,
        REFERENCE_UNAVAILABLE,
        DUPLICATE_IN_PROGRESS,
        ALREADY_ACTIVE,
        ALREADY_REJECTED
    }

    public static DecisionEvaluationResult decided(DecisionRecord decision, String uiMessage, String backendMessage) {
        return new DecisionEvaluationResult(decision, Outcome.DECIDED, uiMessage, backendMessage);
    }

    public static DecisionEvaluationResult of(Outcome outcome, String uiMessage, String backendMessage) {
        return new DecisionEvaluationResult(null, outcome, uiMessage, backendMessage);
    }
}
