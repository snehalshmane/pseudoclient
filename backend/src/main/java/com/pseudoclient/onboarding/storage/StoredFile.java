package com.pseudoclient.onboarding.storage;

public record StoredFile(
        String originalFileName,
        String storedFileName,
        String contentType,
        long sizeBytes
) {
}
