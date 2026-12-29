package com.pseudoclient.onboarding.dto;

import jakarta.validation.Valid;

public record OwnershipDeclarationRequest(
        boolean noNaturalPersonHolds25Percent,
        @Valid SeniorManagingOfficialRequest seniorManagingOfficial
) {
}
