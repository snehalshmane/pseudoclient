package com.pseudoclient.onboarding.decision.rules;

import com.pseudoclient.onboarding.decision.BankPolicyReferenceDataService.PolicyReferenceLists;
import com.pseudoclient.onboarding.decision.BankPolicyRule;
import com.pseudoclient.onboarding.decision.RuleOutcome;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
public class PermittedTransactionGeographiesRule implements BankPolicyRule {

    @Override
    public String ruleIdentifier() {
        return "POL-05";
    }

    @Override
    public String ruleName() {
        return "Permitted transaction geographies";
    }

    @Override
    public String policyThresholdOrReferenceList() {
        return "Sanctioned and high-risk jurisdictions list";
    }

    @Override
    public RuleOutcome evaluate(SubmittedSnapshot snapshot, PolicyReferenceLists referenceData) {
        if (snapshot.banking() == null) {
            return fail("Banking profile and primary transaction countries are missing.");
        }
        Set<String> highRisk = new HashSet<>(referenceData.sanctionedHighRiskCountries());
        Set<String> violating = new LinkedHashSet<>();
        for (String country : snapshot.banking().primaryTransactionCountries()) {
            String normalized = country == null ? "" : country.trim();
            if (highRisk.contains(normalized)) {
                violating.add(normalized);
            }
        }
        if (!violating.isEmpty()) {
            List<String> ordered = new ArrayList<>(violating);
            return fail("Primary transaction countries on the sanctioned and high-risk jurisdiction list: "
                    + String.join(", ", ordered) + ".");
        }
        return pass();
    }
}
