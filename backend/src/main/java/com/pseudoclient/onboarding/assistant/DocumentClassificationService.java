package com.pseudoclient.onboarding.assistant;

import com.pseudoclient.onboarding.domain.DocumentType;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Confirms the advisory mapper output against the accepted document types and
 * source-field allowlists. Story 04 stops at classification and validated
 * proposals; deterministic field validation and merging belong to Story 05.
 */
@Service
public class DocumentClassificationService {

    public record ClassificationOutcome(
            String status,
            String detectedDocumentType,
            String displayType,
            String carryOverStatus,
            String backendMessage,
            List<LlmDocumentMapper.ProposedField> validatedFields
    ) {
    }

    public ClassificationOutcome classify(LlmDocumentMapper.MappingResult mapping) {
        if (mapping == null || mapping.detectedDocumentType() == null) {
            throw new LlmMappingException("Missing detectedDocumentType.");
        }
        String type = mapping.detectedDocumentType();
        if ("UNRECOGNIZED".equals(type)) {
            return new ClassificationOutcome("Completed with warnings", "Unrecognised", "Unrecognised",
                    "Not carried forward", "Uploaded document type outside onboarding scope.", List.of());
        }
        DocumentType documentType;
        try {
            documentType = DocumentType.valueOf(type);
        } catch (IllegalArgumentException ex) {
            throw new LlmMappingException("Unknown detectedDocumentType.");
        }
        List<LlmDocumentMapper.ProposedField> validated = mapping.fields() == null
                ? List.of()
                : List.copyOf(mapping.fields());
        for (LlmDocumentMapper.ProposedField field : validated) {
            if (field == null || !CanonicalFields.isAllowedForType(type, field.canonicalFieldKey())
                    || field.confidence() == null
                    || field.confidence().compareTo(java.math.BigDecimal.ZERO) < 0
                    || field.confidence().compareTo(java.math.BigDecimal.ONE) > 0) {
                throw new LlmMappingException("Invalid canonical field proposal for detected document type.");
            }
        }
        return new ClassificationOutcome("Completed", type, documentType.getLabel(), null, null, validated);
    }

    public static ClassificationOutcome unreadable() {
        return new ClassificationOutcome("Completed with warnings", "Unrecognised", "Unrecognised",
                "Not carried forward", "No readable content extracted from document.", List.of());
    }
}
