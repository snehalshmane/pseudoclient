package com.pseudoclient.onboarding.dto;

import jakarta.validation.constraints.NotBlank;

public record CorporateEntityRequest(
        @NotBlank(message = "Complete all mandatory corporate entity details before continuing.") String legalName,
        String tradingName,
        @NotBlank(message = "Complete all mandatory corporate entity details before continuing.") String legalForm,
        @NotBlank(message = "Complete all mandatory corporate entity details before continuing.") String countryOfIncorporation,
        @NotBlank(message = "Complete all mandatory corporate entity details before continuing.") String companyRegistrationNumber,
        String lei,
        @NotBlank(message = "Complete all mandatory corporate entity details before continuing.") String vatNumber,
        @NotBlank(message = "Complete all mandatory corporate entity details before continuing.") String registeredStreetAddress,
        @NotBlank(message = "Complete all mandatory corporate entity details before continuing.") String registeredPostalCode,
        @NotBlank(message = "Complete all mandatory corporate entity details before continuing.") String registeredCity,
        @NotBlank(message = "Complete all mandatory corporate entity details before continuing.") String registeredCountry,
        @NotBlank(message = "Complete all mandatory corporate entity details before continuing.") String naceCode
) {
}
