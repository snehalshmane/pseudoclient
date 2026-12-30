package com.pseudoclient.onboarding;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pseudoclient.onboarding.assistant.DocumentTextExtractor;
import com.pseudoclient.onboarding.assistant.LlmDocumentMapper;
import com.pseudoclient.onboarding.assistant.PdfTextExtractor;
import com.pseudoclient.onboarding.service.InMemoryOnboardingSessionStore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "pseudoclient.storage.upload-dir=target/test-uploads",
        "spring.datasource.url=jdbc:h2:mem:pseudoclient-test;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
class OnboardingFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InMemoryOnboardingSessionStore sessionStore;

    @MockBean
    private PdfTextExtractor pdfTextExtractor;

    @MockBean
    private LlmDocumentMapper llmDocumentMapper;

    @Test
    void completesFiveStageOnboardingAndLocksSubmittedApplication() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/onboarding/sessions"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.currentStage").value(1))
                .andReturn();
        String sessionId = objectMapper.readTree(created.getResponse().getContentAsString()).get("sessionId").asText();

        // Stage 1
        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage1", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "legalName": "Nordic Freight Holdings B.V.",
                                  "tradingName": "Nordic Freight",
                                  "legalForm": "Besloten Vennootschap (B.V.)",
                                  "countryOfIncorporation": "Netherlands",
                                  "companyRegistrationNumber": "KVK 90000123",
                                  "lei": "549300EXAMPLEDEMO032",
                                  "vatNumber": "NL800000001B01",
                                  "registeredStreetAddress": "Herengracht 250",
                                  "registeredPostalCode": "1016 BV",
                                  "registeredCity": "Amsterdam",
                                  "registeredCountry": "Netherlands",
                                  "naceCode": "49.41 — Freight transport by road (NACE Rev. 2.1)"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStage").value(2));

        // Stage 2
        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage2", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullLegalName": "Clara Lindholm",
                                  "roleOrTitle": "Managing Director",
                                  "dateOfBirth": "14/06/1984",
                                  "nationality": "German",
                                  "streetAddress": "Keizersgracht 400",
                                  "postalCode": "1016 GC",
                                  "city": "Amsterdam",
                                  "country": "Netherlands",
                                  "workEmail": "c.lindholm@nordicfreight.example",
                                  "telephoneNumber": "+31 20 555 0148"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStage").value(3));

        // Stage 3 – first owner, then a second one
        mockMvc.perform(post("/api/onboarding/sessions/{id}/stage3/beneficial-owners", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullLegalName": "Henrik Lindholm",
                                  "dateOfBirth": "22/03/1978",
                                  "nationality": "Dutch",
                                  "countryOfResidence": "Netherlands",
                                  "ownershipPercentage": 60.00,
                                  "pepDeclaration": "No"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.combinedOwnershipPercentage").value(60.0));
        mockMvc.perform(post("/api/onboarding/sessions/{id}/stage3/beneficial-owners", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullLegalName": "Sofia Weber",
                                  "dateOfBirth": "09/11/1981",
                                  "nationality": "German",
                                  "countryOfResidence": "Germany",
                                  "ownershipPercentage": 30.00,
                                  "pepDeclaration": "No"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.combinedOwnershipPercentage").value(90.0));
        mockMvc.perform(post("/api/onboarding/sessions/{id}/stage3/complete", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStage").value(4));

        // Stage 4
        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage4", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "expectedAnnualTurnover": 12500000.00,
                                  "primaryTransactionCountries": ["Netherlands", "Germany", "France", "Belgium"],
                                  "sourceOfFunds": "Commercial road freight and cross-border logistics contract revenue generated within the European Union.",
                                  "privacyNoticeAcknowledged": true,
                                  "dataProcessingConsent": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStage").value(5));

        // Stage 5 – mandatory documents (submission must be blocked before upload)
        mockMvc.perform(post("/api/onboarding/sessions/{id}/submit", sessionId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Upload the Certificate of incorporation before submitting."));

        MockMultipartFile certificate = new MockMultipartFile(
                "file", "certificate-of-incorporation.pdf", "application/pdf", "%PDF-1.4".getBytes());
        mockMvc.perform(multipart("/api/onboarding/sessions/{id}/documents/CERTIFICATE_OF_INCORPORATION", sessionId)
                        .file(certificate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documents.CERTIFICATE_OF_INCORPORATION.originalFileName")
                        .value("certificate-of-incorporation.pdf"));

        MockMultipartFile identity = new MockMultipartFile(
                "file", "signatory-identity-document.png", "image/png",
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});
        mockMvc.perform(multipart("/api/onboarding/sessions/{id}/documents/IDENTITY_DOCUMENT", sessionId)
                        .file(identity))
                .andExpect(status().isOk());

        MvcResult submitted = mockMvc.perform(post("/api/onboarding/sessions/{id}/submit", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationStatus").value("Submitted for compliance review"))
                .andExpect(jsonPath("$.readOnly").value(true))
                .andExpect(jsonPath("$.applicationReference").value(
                        org.hamcrest.Matchers.matchesPattern("^PC-EU-\\d{4}-\\d{6}$")))
                .andExpect(jsonPath("$.submittedTimestamp").value(
                        org.hamcrest.Matchers.matchesPattern("^\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}$")))
                .andReturn();
        JsonNode confirmation = objectMapper.readTree(submitted.getResponse().getContentAsString());
        assertThat(confirmation.get("corporateEntitySummary").asText()).contains("Nordic Freight Holdings B.V.");
        assertThat(confirmation.get("beneficialOwnershipSummary").asText()).contains("90.00%");

        // Submitted application is read-only
        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage1", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "legalName": "Changed Name B.V.",
                                  "legalForm": "Besloten Vennootschap (B.V.)",
                                  "countryOfIncorporation": "Netherlands",
                                  "companyRegistrationNumber": "KVK 90000123",
                                  "vatNumber": "NL800000001B01",
                                  "registeredStreetAddress": "Herengracht 250",
                                  "registeredPostalCode": "1016 BV",
                                  "registeredCity": "Amsterdam",
                                  "registeredCountry": "Netherlands",
                                  "naceCode": "49.41 — Freight transport by road (NACE Rev. 2.1)"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Submitted applications are read-only and cannot be modified."));

        // A new application starts from a blank stage one
        mockMvc.perform(post("/api/onboarding/sessions"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.currentStage").value(1));

        // Sign-out discards the submitted transient session
        mockMvc.perform(delete("/api/onboarding/sessions/{id}", sessionId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/onboarding/sessions/{id}", sessionId))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidLeiAndCombinedOwnershipOverHundredPercent() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/onboarding/sessions")).andReturn();
        String sessionId = objectMapper.readTree(created.getResponse().getContentAsString()).get("sessionId").asText();

        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage1", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "legalName": "Example GmbH",
                                  "legalForm": "Gesellschaft mit beschränkter Haftung (GmbH)",
                                  "countryOfIncorporation": "Germany",
                                  "companyRegistrationNumber": "HRB 12345",
                                  "lei": "SHORTLEI",
                                  "vatNumber": "DE123456789",
                                  "registeredStreetAddress": "Main Street 1",
                                  "registeredPostalCode": "10115",
                                  "registeredCity": "Berlin",
                                  "registeredCountry": "Germany",
                                  "naceCode": "62.01 — Computer programming activities (NACE Rev. 2.1)"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Legal Entity Identifier must contain exactly 20 alphanumeric characters."));

        mockMvc.perform(post("/api/onboarding/sessions/{id}/stage3/beneficial-owners", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullLegalName": "First Owner",
                                  "dateOfBirth": "22/03/1978",
                                  "nationality": "German",
                                  "countryOfResidence": "Germany",
                                  "ownershipPercentage": 70.00,
                                  "pepDeclaration": "No"
                                }
                                """))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/onboarding/sessions/{id}/stage3/beneficial-owners", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullLegalName": "Second Owner",
                                  "dateOfBirth": "22/03/1978",
                                  "nationality": "German",
                                  "countryOfResidence": "Germany",
                                  "ownershipPercentage": 40.00,
                                  "pepDeclaration": "No"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Combined ownership across all beneficial owners must not exceed 100.00%."));
    }

    @Test
    void requiresBothAssistantConsentFlagsAndKeepsStageFourConsentSeparate() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/onboarding/sessions")).andReturn();
        String sessionId = objectMapper.readTree(created.getResponse().getContentAsString()).get("sessionId").asText();

        mockMvc.perform(get("/api/assistant/sessions/{id}/state", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assistantInterfaceState").value("Closed"))
                .andExpect(jsonPath("$.assistantPrivacyAcknowledged").value(false))
                .andExpect(jsonPath("$.assistantExtractionConsent").value(false))
                .andExpect(jsonPath("$.extractionProgressStatus").value("Consent required"));

        mockMvc.perform(put("/api/assistant/sessions/{id}/interface-state", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assistantInterfaceState\":\"Open\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assistantInterfaceState").value("Open"));

        mockMvc.perform(put("/api/assistant/sessions/{id}/consent", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"privacyNoticeAcknowledged\":false,\"automatedExtractionConsent\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("In-assistant privacy notice acknowledgement missing."));

        mockMvc.perform(put("/api/assistant/sessions/{id}/consent", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"privacyNoticeAcknowledged\":true,\"automatedExtractionConsent\":false}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Automated document extraction consent missing."));

        mockMvc.perform(put("/api/assistant/sessions/{id}/consent", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"privacyNoticeAcknowledged\":true,\"automatedExtractionConsent\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assistantPrivacyAcknowledged").value(true))
                .andExpect(jsonPath("$.assistantExtractionConsent").value(true))
                .andExpect(jsonPath("$.bankingProfile").doesNotExist());

        mockMvc.perform(put("/api/assistant/sessions/{id}/interface-state", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assistantInterfaceState\":\"Minimised\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assistantInterfaceState").value("Minimised"));

        mockMvc.perform(put("/api/assistant/sessions/{id}/interface-state", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assistantInterfaceState\":\"Closed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assistantInterfaceState").value("Closed"));

        mockMvc.perform(delete("/api/onboarding/sessions/{id}", sessionId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/assistant/sessions/{id}/state", sessionId))
                .andExpect(status().isNotFound());
    }

    @Test
    void blocksAssistantUploadUntilConsentAndBlocksUnauthenticatedSessionAccess() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/onboarding/sessions")).andReturn();
        String sessionId = objectMapper.readTree(created.getResponse().getContentAsString()).get("sessionId").asText();
        MockMultipartFile certificate = new MockMultipartFile(
                "file", "certificate.pdf", "application/pdf", "%PDF-1.4".getBytes());

        sessionStore.find(sessionId).orElseThrow().setAuthenticatedOnEntry(false);
        mockMvc.perform(get("/api/assistant/sessions/{id}/state", sessionId))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message")
                        .value("Unauthenticated access to onboarding assistant rejected."));
        sessionStore.find(sessionId).orElseThrow().setAuthenticatedOnEntry(true);

        mockMvc.perform(multipart("/api/assistant/sessions/{id}/uploads", sessionId)
                        .file(certificate))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("In-assistant privacy notice acknowledgement missing."));

        sessionStore.find(sessionId).orElseThrow().setAssistantPrivacyAcknowledged(true);
        mockMvc.perform(multipart("/api/assistant/sessions/{id}/uploads", sessionId)
                        .file(certificate))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Automated document extraction consent missing."));
        sessionStore.find(sessionId).orElseThrow().setAssistantPrivacyAcknowledged(false);

        mockMvc.perform(put("/api/assistant/sessions/{id}/consent", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"privacyNoticeAcknowledged\":true,\"automatedExtractionConsent\":true}"))
                .andExpect(status().isOk());

        when(pdfTextExtractor.supports("pdf")).thenReturn(true);
        when(pdfTextExtractor.extract(any(), anyString(), any()))
                .thenReturn(new DocumentTextExtractor.ExtractionResult(
                        "Certificate of incorporation Nordic Freight Holdings B.V.", true, "test"));
        when(llmDocumentMapper.map(anyString()))
                .thenReturn(new LlmDocumentMapper.MappingResult(
                        "CERTIFICATE_OF_INCORPORATION",
                        List.of(new LlmDocumentMapper.ProposedField(
                                "corporate.legalName", "Nordic Freight Holdings B.V.",
                                new BigDecimal("0.96"), "Heading")),
                        null));

        MvcResult uploadResult = mockMvc.perform(multipart("/api/assistant/sessions/{id}/uploads", sessionId)
                        .file(certificate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.extractionProgressStatus").value("Reading document"))
                .andExpect(jsonPath("$.conversationHistory[0]")
                        .value("Document received. Reading document details now."))
                .andExpect(jsonPath("$.assistantUploads").isEmpty())
                .andReturn();
        String uploadId = objectMapper.readTree(uploadResult.getResponse().getContentAsString())
                .get("activeUploadId").asText();

        awaitTerminalStatus(sessionId, uploadId);
        mockMvc.perform(get("/api/assistant/sessions/{id}/uploads/{uploadId}", sessionId, uploadId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.extractionProgressStatus").value("Completed"))
                .andExpect(jsonPath("$.extractionDurationSeconds").isString())
                .andExpect(jsonPath("$.assistantUploads[0].originalFileName").value("certificate.pdf"))
                .andExpect(jsonPath("$.assistantUploads[0].detectedDocumentType")
                        .value("Certificate of incorporation"));

        mockMvc.perform(get("/api/assistant/sessions/{id}/state", "unknown-session"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message")
                        .value("Onboarding session not found or has expired."));
    }

    @Test
    void validatesStageFourFieldsAndKeepsBothGdprAcknowledgementsMandatory() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/onboarding/sessions")).andReturn();
        String sessionId = objectMapper.readTree(created.getResponse().getContentAsString()).get("sessionId").asText();

        mockMvc.perform(put("/api/assistant/sessions/{id}/consent", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"privacyNoticeAcknowledged\":true,\"automatedExtractionConsent\":true}"))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage4", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"expectedAnnualTurnover":-1.00,"primaryTransactionCountries":["Netherlands"],"sourceOfFunds":"Valid source","privacyNoticeAcknowledged":true,"dataProcessingConsent":true}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Annual turnover must exceed 0.00 EUR."));

        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage4", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"expectedAnnualTurnover":0.00,"primaryTransactionCountries":["Netherlands"],"sourceOfFunds":"Valid source","privacyNoticeAcknowledged":true,"dataProcessingConsent":true}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Annual turnover must exceed 0.00 EUR."));

        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage4", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"expectedAnnualTurnover":100.00,"primaryTransactionCountries":["Netherlands"],"sourceOfFunds":"%s","privacyNoticeAcknowledged":true,"dataProcessingConsent":true}
                                """.formatted("A".repeat(501))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Source of funds exceeded 500 characters."));

        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage4", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"expectedAnnualTurnover":100.00,"primaryTransactionCountries":[],"sourceOfFunds":"Valid source","privacyNoticeAcknowledged":true,"dataProcessingConsent":true}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Primary transaction country selection is empty."));

        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage4", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"expectedAnnualTurnover":100.00,"primaryTransactionCountries":["Netherlands"],"sourceOfFunds":"Valid source","privacyNoticeAcknowledged":false,"dataProcessingConsent":true}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("GDPR privacy notice acknowledgement missing."));

        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage4", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"expectedAnnualTurnover":100.00,"primaryTransactionCountries":["Netherlands"],"sourceOfFunds":"Valid source","privacyNoticeAcknowledged":true,"dataProcessingConsent":false}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("GDPR data processing consent missing."));

        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage4", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"expectedAnnualTurnover":100.00,"primaryTransactionCountries":["Netherlands"],"sourceOfFunds":"Valid source","privacyNoticeAcknowledged":true,"dataProcessingConsent":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStage").value(5))
                .andExpect(jsonPath("$.bankingProfile.privacyNoticeAcknowledged").value(true))
                .andExpect(jsonPath("$.bankingProfile.dataProcessingConsent").value(true));
    }

    private void awaitTerminalStatus(String sessionId, String uploadId) throws Exception {
        for (int attempt = 0; attempt < 100; attempt++) {
            MvcResult result = mockMvc.perform(
                            get("/api/assistant/sessions/{id}/uploads/{uploadId}", sessionId, uploadId))
                    .andExpect(status().isOk())
                    .andReturn();
            String status = objectMapper.readTree(result.getResponse().getContentAsString())
                    .get("extractionProgressStatus").asText();
            if (!"Reading document".equals(status)) {
                return;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("Assistant extraction did not reach a terminal status.");
    }
}
