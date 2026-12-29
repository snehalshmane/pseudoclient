package com.pseudoclient.onboarding.decision.rules;

import com.pseudoclient.onboarding.decision.BankPolicyReferenceDataService.PolicyReferenceLists;
import com.pseudoclient.onboarding.decision.BankPolicyRule;
import com.pseudoclient.onboarding.decision.RuleOutcome;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Official;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot.Owner;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class NoPepRule implements BankPolicyRule {

    @Override
    public String ruleIdentifier() {
        return "POL-02";
    }

    @Override
    public String ruleName() {
        return "No Politically Exposed Persons";
    }

    @Override
    public String policyThresholdOrReferenceList() {
        return "PEP declaration equals No";
    }

    @Override
    public RuleOutcome evaluate(SubmittedSnapshot snapshot, PolicyReferenceLists referenceData) {
        if (snapshot.noNaturalPersonHolds25Percent()) {
            Official official = snapshot.seniorManagingOfficial();
            if (official == null || official.pepDeclaration() == null || official.pepDeclaration().isBlank()) {
                return fail("Senior managing official PEP declaration is missing.");
            }
            if (!"No".equals(official.pepDeclaration().trim())) {
                return fail("Senior managing official PEP declaration is '"
                        + official.pepDeclaration().trim() + "' instead of No.");
            }
            return pass();
        }

        List<Owner> owners = snapshot.beneficialOwners();
        if (owners.isEmpty()) {
            return fail("No beneficial owners are declared and the alternative ownership declaration is not selected.");
        }
        List<String> nonPepCompliant = new ArrayList<>();
        for (Owner owner : owners) {
            String declaration = owner.pepDeclaration() == null ? "" : owner.pepDeclaration().trim();
            if (!"No".equals(declaration)) {
                String name = owner.fullLegalName() == null || owner.fullLegalName().isBlank()
                        ? "(unnamed beneficial owner)" : owner.fullLegalName();
                String shown = declaration.isEmpty() ? "(missing)" : declaration;
                nonPepCompliant.add(name + " (PEP declaration: " + shown + ")");
            }
        }
        if (!nonPepCompliant.isEmpty()) {
            return fail("Beneficial owner PEP declaration must be No: " + String.join(", ", nonPepCompliant) + ".");
        }
        return pass();
    }
}
