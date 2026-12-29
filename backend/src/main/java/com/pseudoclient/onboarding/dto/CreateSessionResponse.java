package com.pseudoclient.onboarding.dto;

import com.pseudoclient.onboarding.domain.SessionStatus;

public record CreateSessionResponse(
        String sessionId,
        int currentStage,
        SessionStatus status
) {
}
