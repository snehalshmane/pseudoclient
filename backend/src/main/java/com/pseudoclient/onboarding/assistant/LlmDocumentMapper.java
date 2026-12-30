package com.pseudoclient.onboarding.assistant;

import java.math.BigDecimal;
import java.util.List;

/** Advisory document classification and field-mapping port implemented by OpenRouter. */
public interface LlmDocumentMapper {

    record ProposedField(
            String canonicalFieldKey,
            String value,
            BigDecimal confidence,
            String sourceEvidence
    ) {
    }

    record MappingResult(
            String detectedDocumentType,
            List<ProposedField> fields,
            String unmappedText
    ) {
    }

    MappingResult map(String normalizedText);
}
