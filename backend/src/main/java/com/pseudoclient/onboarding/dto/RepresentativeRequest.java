package com.pseudoclient.onboarding.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record RepresentativeRequest(
        @NotBlank(message = "Complete all mandatory authorised representative details before continuing.") String fullLegalName,
        @NotBlank(message = "Complete all mandatory authorised representative details before continuing.") String roleOrTitle,
        @NotBlank(message = "Enter the date of birth in dd/MM/yyyy format.") String dateOfBirth,
        @NotBlank(message = "Complete all mandatory authorised representative details before continuing.") String nationality,
        @NotBlank(message = "Complete all mandatory authorised representative details before continuing.") String streetAddress,
        @NotBlank(message = "Complete all mandatory authorised representative details before continuing.") String postalCode,
        @NotBlank(message = "Complete all mandatory authorised representative details before continuing.") String city,
        @NotBlank(message = "Complete all mandatory authorised representative details before continuing.") String country,
        @NotBlank(message = "Enter a valid work email address.") @Email(message = "Enter a valid work email address.") String workEmail,
        @NotBlank(message = "Enter the telephone number in international format starting with +.") @Pattern(regexp = "^\\+[0-9 ()-]{6,}$", message = "Enter the telephone number in international format starting with +.") String telephoneNumber
) {
}
