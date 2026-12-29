package com.pseudoclient.onboarding.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record SeniorManagingOfficialRequest(
        @NotBlank(message = "Complete all mandatory senior managing official details before continuing.") String fullLegalName,
        @NotBlank(message = "Enter the date of birth in dd/MM/yyyy format.") String dateOfBirth,
        @NotBlank(message = "Complete all mandatory senior managing official details before continuing.") String nationality,
        @NotBlank(message = "Complete all mandatory senior managing official details before continuing.") String countryOfResidence,
        @NotBlank(message = "Complete all mandatory senior managing official details before continuing.") String roleOrPosition,
        @NotBlank(message = "Select a PEP declaration.") @Pattern(regexp = "Yes|No", message = "Select a PEP declaration.") String pepDeclaration
) {
}
