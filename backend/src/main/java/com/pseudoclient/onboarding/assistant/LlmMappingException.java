package com.pseudoclient.onboarding.assistant;

/** Signals an unavailable model provider or invalid model output; never carries document text. */
public class LlmMappingException extends RuntimeException {

    public LlmMappingException(String message) {
        super(message);
    }

    public LlmMappingException(String message, Throwable cause) {
        super(message, cause);
    }
}
