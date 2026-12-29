package com.pseudoclient.onboarding.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class BankingProfileConsent {
    private BigDecimal expectedAnnualTurnover;
    private List<String> primaryTransactionCountries = new ArrayList<>();
    private String sourceOfFunds;
    private boolean privacyNoticeAcknowledged;
    private boolean dataProcessingConsent;

    public BigDecimal getExpectedAnnualTurnover() { return expectedAnnualTurnover; }
    public void setExpectedAnnualTurnover(BigDecimal expectedAnnualTurnover) { this.expectedAnnualTurnover = expectedAnnualTurnover; }
    public List<String> getPrimaryTransactionCountries() { return primaryTransactionCountries; }
    public void setPrimaryTransactionCountries(List<String> primaryTransactionCountries) {
        this.primaryTransactionCountries = primaryTransactionCountries == null ? new ArrayList<>() : new ArrayList<>(primaryTransactionCountries);
    }
    public String getSourceOfFunds() { return sourceOfFunds; }
    public void setSourceOfFunds(String sourceOfFunds) { this.sourceOfFunds = sourceOfFunds; }
    public boolean isPrivacyNoticeAcknowledged() { return privacyNoticeAcknowledged; }
    public void setPrivacyNoticeAcknowledged(boolean privacyNoticeAcknowledged) { this.privacyNoticeAcknowledged = privacyNoticeAcknowledged; }
    public boolean isDataProcessingConsent() { return dataProcessingConsent; }
    public void setDataProcessingConsent(boolean dataProcessingConsent) { this.dataProcessingConsent = dataProcessingConsent; }
}
