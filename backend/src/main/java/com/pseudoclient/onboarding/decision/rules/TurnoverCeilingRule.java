package com.pseudoclient.onboarding.decision.rules;

import com.pseudoclient.onboarding.decision.BankPolicyReferenceDataService.PolicyReferenceLists;
import com.pseudoclient.onboarding.decision.BankPolicyRule;
import com.pseudoclient.onboarding.decision.RuleOutcome;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

@Component
public class TurnoverCeilingRule implements BankPolicyRule {

    public static final BigDecimal MAX_TURNOVER_EUR = new BigDecimal("50000000.00");

    @Override
    public String ruleIdentifier() {
        return "POL-03";
    }

    @Override
    public String ruleName() {
        return "Turnover ceiling";
    }

    @Override
    public String policyThresholdOrReferenceList() {
        return "Maximum EUR 50,000,000.00";
    }

    @Override
    public RuleOutcome evaluate(SubmittedSnapshot snapshot, PolicyReferenceLists referenceData) {
        BigDecimal turnover = snapshot.banking() == null ? null : snapshot.banking().expectedAnnualTurnover();
        if (turnover == null) {
            return fail("Expected annual turnover is missing.");
        }
        if (turnover.compareTo(MAX_TURNOVER_EUR) > 0) {
            return fail("Expected annual turnover EUR " + formatAmount(turnover)
                    + " exceeds the maximum EUR 50,000,000.00 automated onboarding limit.");
        }
        return pass();
    }

    private static String formatAmount(BigDecimal value) {
        return new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US)).format(value);
    }
}
