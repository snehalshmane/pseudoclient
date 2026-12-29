package com.pseudoclient.onboarding.decision;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Objects;

public record DecisionRecord(
        String decisionRecordIdentifier,
        String applicationReference,
        String decisionOutcome,
        String decisionMode,
        String corporateCustomerIdentifier,
        String decisionTimestamp,
        String evaluationDurationSeconds,
        List<RuleOutcome> ruleOutcomes,
        String recordLockStatus
) {
    public static final String MODE_FULLY_AUTOMATED = "Fully automated";
    public static final String LOCK_READ_ONLY = "Read-only";
    public static final String OUTCOME_ACTIVE = "Active";
    public static final String OUTCOME_REJECTED = "Rejected";
    public static final BigDecimal MAX_DURATION_SECONDS = new BigDecimal("300.00");

    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);

    public DecisionRecord {
        Objects.requireNonNull(decisionRecordIdentifier, "decisionRecordIdentifier");
        Objects.requireNonNull(applicationReference, "applicationReference");
        if (!OUTCOME_ACTIVE.equals(decisionOutcome) && !OUTCOME_REJECTED.equals(decisionOutcome)) {
            throw new IllegalArgumentException("Decision outcome must be Active or Rejected.");
        }
        if (!MODE_FULLY_AUTOMATED.equals(decisionMode)) {
            throw new IllegalArgumentException("Decision mode must be Fully automated.");
        }
        if (!LOCK_READ_ONLY.equals(recordLockStatus)) {
            throw new IllegalArgumentException("Record lock status must be Read-only.");
        }
        if (decisionTimestamp == null || !isValidTimestamp(decisionTimestamp)) {
            throw new IllegalArgumentException("Decision timestamp must be formatted as dd/MM/yyyy HH:mm:ss.");
        }
        if (evaluationDurationSeconds == null
                || !evaluationDurationSeconds.matches("^\\d+\\.\\d{2}$")
                || new BigDecimal(evaluationDurationSeconds).compareTo(MAX_DURATION_SECONDS) > 0) {
            throw new IllegalArgumentException("Evaluation duration must have two decimal places and not exceed 300.00.");
        }
        ruleOutcomes = ruleOutcomes == null ? List.of() : List.copyOf(ruleOutcomes);
        if (ruleOutcomes.size() != 6 || ruleOutcomes.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Decision record must contain exactly six rule outcomes.");
        }
        if (OUTCOME_ACTIVE.equals(decisionOutcome)) {
            if (corporateCustomerIdentifier == null
                    || !corporateCustomerIdentifier.matches("^PC-CUST-\\d{4}-\\d{6}$")) {
                throw new IllegalArgumentException("Active decision requires a PC-CUST-YYYY-NNNNNN customer identifier.");
            }
            if (ruleOutcomes.stream().anyMatch(outcome -> outcome.ruleResult() != RuleResult.Pass)) {
                throw new IllegalArgumentException("Active decision requires all six rule outcomes to be Pass.");
            }
        }
        if (OUTCOME_REJECTED.equals(decisionOutcome)) {
            if (corporateCustomerIdentifier != null && !corporateCustomerIdentifier.isBlank()) {
                throw new IllegalArgumentException("Rejected decision must not have a corporate customer identifier.");
            }
            if (ruleOutcomes.stream().noneMatch(outcome -> outcome.ruleResult() == RuleResult.Fail)) {
                throw new IllegalArgumentException("Rejected decision requires at least one Fail rule outcome.");
            }
        }
    }

    public static DecisionRecord active(String decisionRecordIdentifier, String applicationReference,
                                        String corporateCustomerIdentifier, String decisionTimestamp,
                                        String evaluationDurationSeconds, List<RuleOutcome> ruleOutcomes) {
        return new DecisionRecord(decisionRecordIdentifier, applicationReference, OUTCOME_ACTIVE,
                MODE_FULLY_AUTOMATED, corporateCustomerIdentifier, decisionTimestamp,
                evaluationDurationSeconds, ruleOutcomes, LOCK_READ_ONLY);
    }

    public static DecisionRecord rejected(String decisionRecordIdentifier, String applicationReference,
                                          String decisionTimestamp, String evaluationDurationSeconds,
                                          List<RuleOutcome> ruleOutcomes) {
        return new DecisionRecord(decisionRecordIdentifier, applicationReference, OUTCOME_REJECTED,
                MODE_FULLY_AUTOMATED, null, decisionTimestamp,
                evaluationDurationSeconds, ruleOutcomes, LOCK_READ_ONLY);
    }

    private static boolean isValidTimestamp(String value) {
        if (!value.matches("^\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}$")) {
            return false;
        }
        try {
            LocalDateTime.parse(value, TIMESTAMP_FORMAT);
            return true;
        } catch (DateTimeParseException ex) {
            return false;
        }
    }
}
