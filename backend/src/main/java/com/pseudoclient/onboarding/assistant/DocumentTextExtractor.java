package com.pseudoclient.onboarding.assistant;

import java.nio.file.Path;

/**
 * Local, session-scoped text extraction contract. Implementations must never
 * transmit document bytes or filesystem paths to an external service.
 */
public interface DocumentTextExtractor {

    record ExtractionResult(String normalizedText, boolean readable, String method) {
    }

    boolean supports(String extension);

    ExtractionResult extract(Path file, String extension, Path tempDirectory);

    /** Strips control content, collapses whitespace, and bounds text before any model call. */
    static String normalize(String rawText, int maxCharacters) {
        if (rawText == null || rawText.isBlank()) {
            return "";
        }
        String stripped = rawText.replaceAll("[^\\p{L}\\p{N}\\p{P}\\p{Z}\\r\\n\\t]", " ");
        String normalized = stripped.replaceAll("\\s+", " ").trim();
        int limit = Math.max(1, maxCharacters);
        return normalized.length() > limit ? normalized.substring(0, limit) : normalized;
    }
}
