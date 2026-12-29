package com.pseudoclient.onboarding.decision;

import com.pseudoclient.onboarding.repository.SubmittedSnapshot;

public interface BankPolicyRule {

    String ruleIdentifier();

    String ruleName();

    String policyThresholdOrReferenceList();

    RuleOutcome evaluate(SubmittedSnapshot snapshot, BankPolicyReferenceDataService.PolicyReferenceLists referenceData);

    default RuleOutcome pass() {
        return RuleOutcome.pass(ruleIdentifier(), ruleName(), policyThresholdOrReferenceList());
    }

    default RuleOutcome fail(String reason) {
        return RuleOutcome.fail(ruleIdentifier(), ruleName(), policyThresholdOrReferenceList(), reason);
    }
}
