package com.pseudoclient.onboarding.decision.rules;

import com.pseudoclient.onboarding.decision.BankPolicyReferenceDataService.PolicyReferenceLists;
import com.pseudoclient.onboarding.decision.BankPolicyRule;
import com.pseudoclient.onboarding.decision.RuleOutcome;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Corporate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class EuIncorporationDomicileRule implements BankPolicyRule {

    @Override
    public String ruleIdentifier() {
        return "POL-01";
    }

    @Override
    public String ruleName() {
        return "EU incorporation and domicile";
    }

    @Override
    public String policyThresholdOrReferenceList() {
        return "EU member states list";
    }

    @Override
    public RuleOutcome evaluate(SubmittedSnapshot snapshot, PolicyReferenceLists referenceData) {
        Set<String> euStates = new HashSet<>(referenceData.euMemberStates());
        Corporate corporate = snapshot.corporate();
        List<String> failures = new ArrayList<>();
        if (corporate == null) {
            failures.add("Corporate entity details are missing");
        } else {
            String incorporation = normalize(corporate.countryOfIncorporation());
            String registered = normalize(corporate.registeredCountry());
            if (!euStates.contains(incorporation)) {
                failures.add("Country of incorporation '" + display(incorporation)
                        + "' is not in the configured EU member states list");
            }
            if (!euStates.contains(registered)) {
                failures.add("Registered office country '" + display(registered)
                        + "' is not in the configured EU member states list");
            }
        }
        return failures.isEmpty() ? pass() : fail(String.join("; ", failures) + ".");
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private static String display(String value) {
        return value.isEmpty() ? "(missing)" : value;
    }
}
