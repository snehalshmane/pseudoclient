package com.pseudoclient.onboarding.assistant;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentClassificationServiceTest {

    private final DocumentClassificationService service = new DocumentClassificationService();

    @Test
    void confirmsRecognizedTypeAndValidatedAllowlistedProposals() {
        LlmDocumentMapper.MappingResult mapping = new LlmDocumentMapper.MappingResult(
                "CERTIFICATE_OF_INCORPORATION",
                List.of(new LlmDocumentMapper.ProposedField(
                        "corporate.legalName", "Nordic Freight B.V.", new BigDecimal("0.96"), "Heading")),
                null);

        DocumentClassificationService.ClassificationOutcome outcome = service.classify(mapping);

        assertThat(outcome.status()).isEqualTo("Completed");
        assertThat(outcome.displayType()).isEqualTo("Certificate of incorporation");
        assertThat(outcome.validatedFields()).hasSize(1);
    }

    @Test
    void marksUnrecognizedTypeWithoutApplyingFields() {
        DocumentClassificationService.ClassificationOutcome outcome = service.classify(
                new LlmDocumentMapper.MappingResult("UNRECOGNIZED", List.of(), "No accepted type"));

        assertThat(outcome.status()).isEqualTo("Completed with warnings");
        assertThat(outcome.displayType()).isEqualTo("Unrecognised");
        assertThat(outcome.carryOverStatus()).isEqualTo("Not carried forward");
        assertThat(outcome.backendMessage()).isEqualTo("Uploaded document type outside onboarding scope.");
        assertThat(outcome.validatedFields()).isEmpty();
    }

    @Test
    void rejectsFieldsOutsideSourceDocumentAllowlist() {
        LlmDocumentMapper.MappingResult mapping = new LlmDocumentMapper.MappingResult(
                "CERTIFICATE_OF_INCORPORATION",
                List.of(new LlmDocumentMapper.ProposedField(
                        "representative.dateOfBirth", "01/01/1990", new BigDecimal("0.99"), "ID card")),
                null);

        assertThatThrownBy(() -> service.classify(mapping))
                .isInstanceOf(LlmMappingException.class);
    }

    @Test
    void rejectsUnknownTypeAndOutOfRangeConfidence() {
        assertThatThrownBy(() -> service.classify(
                new LlmDocumentMapper.MappingResult("UNKNOWN_TYPE", List.of(), null)))
                .isInstanceOf(LlmMappingException.class);

        assertThatThrownBy(() -> service.classify(new LlmDocumentMapper.MappingResult(
                "IDENTITY_DOCUMENT",
                List.of(new LlmDocumentMapper.ProposedField(
                        "beneficialOwner.bo-1.fullLegalName", "Alice", new BigDecimal("-0.1"), "Name")),
                null)))
                .isInstanceOf(LlmMappingException.class);
    }

    @Test
    void unreadableOutcomeUsesExactAc28BackendMessage() {
        DocumentClassificationService.ClassificationOutcome outcome = DocumentClassificationService.unreadable();

        assertThat(outcome.status()).isEqualTo("Completed with warnings");
        assertThat(outcome.backendMessage()).isEqualTo("No readable content extracted from document.");
        assertThat(outcome.carryOverStatus()).isEqualTo("Not carried forward");
    }
}
