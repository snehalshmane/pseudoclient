package com.pseudoclient.onboarding.dto;

public record AssistantConsentRequest(
        boolean privacyNoticeAcknowledged,
        boolean automatedExtractionConsent
) {
}
