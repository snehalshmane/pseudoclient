package com.pseudoclient.onboarding.decision;

import com.pseudoclient.onboarding.repository.SubmittedSnapshot;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
public class BankPolicyEvaluator {

    private final List<BankPolicyRule> rules;
    private final BankPolicyReferenceDataService referenceDataService;

    public BankPolicyEvaluator(List<BankPolicyRule> rules,
                               BankPolicyReferenceDataService referenceDataService) {
        this.rules = rules.stream()
                .sorted(Comparator.comparing(BankPolicyRule::ruleIdentifier))
                .toList();
        this.referenceDataService = referenceDataService;
    }

    public List<RuleOutcome> evaluateAll(SubmittedSnapshot snapshot) {
        BankPolicyReferenceDataService.PolicyReferenceLists referenceData =
                referenceDataService.loadRequiredLists();
        List<RuleOutcome> outcomes = new ArrayList<>(rules.size());
        for (BankPolicyRule rule : rules) {
            outcomes.add(rule.evaluate(snapshot, referenceData));
        }
        return List.copyOf(outcomes);
    }

    public boolean allPassed(List<RuleOutcome> outcomes) {
        return outcomes != null
                && outcomes.size() == 6
                && outcomes.stream().allMatch(outcome -> outcome.ruleResult() == RuleResult.Pass);
    }
}
