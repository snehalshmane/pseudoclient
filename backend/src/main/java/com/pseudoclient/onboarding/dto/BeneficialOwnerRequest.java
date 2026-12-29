package com.pseudoclient.onboarding.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;

public record BeneficialOwnerRequest(
        @NotBlank(message = "Complete all mandatory beneficial owner fields.") String fullLegalName,
        @NotBlank(message = "Enter the date of birth in dd/MM/yyyy format.") String dateOfBirth,
        @NotBlank(message = "Complete all mandatory beneficial owner fields.") String nationality,
        @NotBlank(message = "Complete all mandatory beneficial owner fields.") String countryOfResidence,
        @NotNull(message = "Each declared beneficial owner must hold at least 25.00% ownership or control.") @DecimalMin(value = "25.00", message = "Each declared beneficial owner must hold at least 25.00% ownership or control.") @DecimalMax(value = "100.00", message = "Ownership percentage must not exceed 100.00%.") BigDecimal ownershipPercentage,
        @NotBlank(message = "Select a PEP declaration.") @Pattern(regexp = "Yes|No", message = "Select a PEP declaration.") String pepDeclaration
) {
}
