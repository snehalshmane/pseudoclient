package com.pseudoclient.onboarding.decision;

import java.util.Objects;

public record RuleOutcome(
        String ruleIdentifier,
        String ruleName,
        String policyThresholdOrReferenceList,
        RuleResult ruleResult,
        String failureReason
) {
    public RuleOutcome {
        Objects.requireNonNull(ruleIdentifier, "ruleIdentifier");
        Objects.requireNonNull(ruleName, "ruleName");
        Objects.requireNonNull(policyThresholdOrReferenceList, "policyThresholdOrReferenceList");
        Objects.requireNonNull(ruleResult, "ruleResult");
        if (ruleResult == RuleResult.Fail && (failureReason == null || failureReason.isBlank())) {
            throw new IllegalArgumentException("A failed rule outcome requires a plain-language failure reason.");
        }
    }

    public static RuleOutcome pass(String ruleIdentifier, String ruleName, String thresholdOrList) {
        return new RuleOutcome(ruleIdentifier, ruleName, thresholdOrList, RuleResult.Pass, null);
    }

    public static RuleOutcome fail(String ruleIdentifier, String ruleName, String thresholdOrList, String reason) {
        return new RuleOutcome(ruleIdentifier, ruleName, thresholdOrList, RuleResult.Fail, reason);
    }
}
