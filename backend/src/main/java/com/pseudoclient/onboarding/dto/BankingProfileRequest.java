package com.pseudoclient.onboarding.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record BankingProfileRequest(
        @NotNull(message = "Expected annual turnover must be greater than 0.00 EUR.") @DecimalMin(value = "0.01", message = "Expected annual turnover must be greater than 0.00 EUR.") BigDecimal expectedAnnualTurnover,
        @NotEmpty(message = "Select at least one primary transaction country.") List<String> primaryTransactionCountries,
        @NotBlank(message = "Source of funds is required.") @Size(max = 500, message = "Source of funds must not exceed 500 characters.") String sourceOfFunds,
        boolean privacyNoticeAcknowledged,
        boolean dataProcessingConsent
) {
}
