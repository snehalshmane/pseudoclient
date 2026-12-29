package com.pseudoclient.onboarding.decision.rules;

import com.pseudoclient.onboarding.decision.BankPolicyReferenceDataService.PolicyReferenceLists;
import com.pseudoclient.onboarding.decision.BankPolicyRule;
import com.pseudoclient.onboarding.decision.RuleOutcome;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

@Component
public class PermittedIndustrySectorRule implements BankPolicyRule {

    @Override
    public String ruleIdentifier() {
        return "POL-04";
    }

    @Override
    public String ruleName() {
        return "Permitted industry sector";
    }

    @Override
    public String policyThresholdOrReferenceList() {
        return "Prohibited NACE Rev. 2.1 sectors list";
    }

    @Override
    public RuleOutcome evaluate(SubmittedSnapshot snapshot, PolicyReferenceLists referenceData) {
        String rawNace = snapshot.corporate() == null ? null : snapshot.corporate().naceCode();
        String canonicalCode = canonicalNaceCode(rawNace);
        if (canonicalCode.isEmpty()) {
            return fail("Industry classification (NACE code) is missing.");
        }
        Set<String> prohibited = new HashSet<>();
        for (String entry : referenceData.prohibitedNaceCodes()) {
            prohibited.add(canonicalNaceCode(entry));
        }
        if (prohibited.contains(canonicalCode)) {
            return fail("Industry classification NACE code " + canonicalCode
                    + " is on the configured prohibited NACE Rev. 2.1 sectors list.");
        }
        return pass();
    }

    public static String canonicalNaceCode(String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.trim();
        int labelSeparator = value.indexOf(" — ");
        if (labelSeparator >= 0) {
            value = value.substring(0, labelSeparator).trim();
        }
        int whitespace = value.indexOf(' ');
        if (whitespace >= 0) {
            value = value.substring(0, whitespace).trim();
        }
        return value;
    }
}
