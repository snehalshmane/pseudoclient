package com.pseudoclient.onboarding;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pseudoclient.onboarding.decision.BankPolicyReferenceDataService;
import com.pseudoclient.onboarding.decision.RuleResult;
import com.pseudoclient.onboarding.events.ApplicationSubmittedEvent;
import com.pseudoclient.onboarding.repository.InMemorySubmittedApplicationStore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "pseudoclient.storage.upload-dir=target/test-uploads-decision",
        "spring.datasource.url=jdbc:h2:mem:pseudoclient-decision-test;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@RecordApplicationEvents
class DecisionSubmissionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApplicationEvents applicationEvents;

    @Autowired
    private InMemorySubmittedApplicationStore submittedStore;

    @Autowired
    private BankPolicyReferenceDataService referenceDataService;

    @Test
    void successfulStageFiveCommitTriggersOneEventAndUpdatesDecisionToActiveAtomically() throws Exception {
        assertThat(referenceDataService.loadRequiredLists().euMemberStates()).hasSize(27);
        assertThat(referenceDataService.loadRequiredLists().prohibitedNaceCodes()).isNotNull().isEmpty();
        assertThat(referenceDataService.loadRequiredLists().sanctionedHighRiskCountries()).isNotNull().isEmpty();

        String sessionId = createSession();
        mockMvc.perform(get("/api/onboarding/sessions/{id}/decision", sessionId))
                .andExpect(status().isConflict());

        completeStages(sessionId);

        MvcResult submitted = mockMvc.perform(post("/api/onboarding/sessions/{id}/submit", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationStatus").value("Submitted for compliance review"))
                .andExpect(jsonPath("$.readOnly").value(true))
                .andExpect(jsonPath("$.applicationReference").value(
                        org.hamcrest.Matchers.matchesPattern("^PC-EU-\\d{4}-\\d{6}$")))
                .andReturn();
        String reference = objectMapper.readTree(submitted.getResponse().getContentAsString())
                .get("applicationReference").asText();

        assertThat(submittedStore.findBySessionId(sessionId)).isPresent();
        List<ApplicationSubmittedEvent> matchingEvents = applicationEvents.stream(ApplicationSubmittedEvent.class)
                .filter(event -> sessionId.equals(event.sessionId()))
                .toList();
        assertThat(matchingEvents).hasSize(1);
        ApplicationSubmittedEvent event = matchingEvents.get(0);
        assertThat(event.applicationReference()).isEqualTo(reference);
        assertThat(event.incomingStatus()).isEqualTo("Submitted for compliance review");
        assertThat(event.triggerTimestamp()).matches("^\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}$");

        JsonNode decisionJson = awaitCompletedDecision(sessionId);
        assertThat(decisionJson.get("applicationReference").asText()).isEqualTo(reference);
        assertThat(decisionJson.get("applicationStatus").asText()).isEqualTo("Active");
        assertThat(decisionJson.get("corporateCustomerIdentifier").asText())
                .matches("^PC-CUST-\\d{4}-\\d{6}$");
        assertThat(decisionJson.get("decisionTimestamp").asText())
                .matches("^\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}$");

        JsonNode decision = decisionJson.get("decision");
        assertThat(decision).isNotNull();
        assertThat(decision.get("decisionOutcome").asText()).isEqualTo("Active");
        assertThat(decision.get("decisionMode").asText()).isEqualTo("Fully automated");
        assertThat(decision.get("decisionRecordIdentifier").asText()).matches("^PC-DEC-\\d{4}-\\d{6}$");
        assertThat(decision.get("corporateCustomerIdentifier").asText())
                .isEqualTo(decisionJson.get("corporateCustomerIdentifier").asText());
        assertThat(decision.get("evaluationDurationSeconds").asText()).matches("^\\d+\\.\\d{2}$");
        assertThat(decision.get("recordLockStatus").asText()).isEqualTo("Read-only");
        assertThat(decision.get("ruleOutcomes")).hasSize(6);
        for (JsonNode outcome : decision.get("ruleOutcomes")) {
            assertThat(outcome.get("ruleResult").asText()).isEqualTo(RuleResult.Pass.name());
            assertThat(outcome.get("failureReason").isNull()).isTrue();
        }

        MvcResult sessionAfter = mockMvc.perform(get("/api/onboarding/sessions/{id}", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED_FOR_COMPLIANCE_REVIEW"))
                .andExpect(jsonPath("$.readOnly").value(true))
                .andExpect(jsonPath("$.currentStage").value(6))
                .andExpect(jsonPath("$.corporateEntity.legalName").value("Nordic Freight Holdings B.V."))
                .andExpect(jsonPath("$.corporateEntity.tradingName").doesNotExist())
                .andExpect(jsonPath("$.documents.CERTIFICATE_OF_INCORPORATION.verified").value(true))
                .andExpect(jsonPath("$.documents.IDENTITY_DOCUMENT.verified").value(true))
                .andReturn();
        JsonNode sessionNode = objectMapper.readTree(sessionAfter.getResponse().getContentAsString());
        assertThat(sessionNode.get("applicationReference").asText()).isEqualTo(reference);
        assertThat(sessionNode.get("documents").size()).isEqualTo(2);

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

        JsonNode secondRead = objectMapper.readTree(mockMvc.perform(
                        get("/api/onboarding/sessions/{id}/decision", sessionId))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(secondRead.get("decision").get("decisionRecordIdentifier").asText())
                .isEqualTo(decision.get("decisionRecordIdentifier").asText());
        assertThat(secondRead.get("corporateCustomerIdentifier").asText())
                .isEqualTo(decisionJson.get("corporateCustomerIdentifier").asText());

        mockMvc.perform(delete("/api/onboarding/sessions/{id}", sessionId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/onboarding/sessions/{id}/decision", sessionId))
                .andExpect(status().isNotFound());
    }

    @Test
    void failedSubmissionPublishesNoEventAndCreatesNoSubmittedRecordOrDecision() throws Exception {
        String sessionId = createSession();
        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage1", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "legalName": "Nordic Freight Holdings B.V.",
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
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/onboarding/sessions/{id}/submit", sessionId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Complete all mandatory authorised representative details before continuing."));

        assertThat(submittedStore.findBySessionId(sessionId)).isEmpty();
        assertThat(applicationEvents.stream(ApplicationSubmittedEvent.class)
                .filter(event -> sessionId.equals(event.sessionId())).count()).isZero();
        mockMvc.perform(get("/api/onboarding/sessions/{id}/decision", sessionId))
                .andExpect(status().isConflict());
    }

    @Test
    void decisionEndpointRejectsUnknownSession() throws Exception {
        mockMvc.perform(get("/api/onboarding/sessions/does-not-exist/decision"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Onboarding session not found or has expired."));
    }

    private String createSession() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/onboarding/sessions"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(created.getResponse().getContentAsString()).get("sessionId").asText();
    }

    private void completeStages(String sessionId) throws Exception {
        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage1", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "legalName": "Nordic Freight Holdings B.V.",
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
                .andExpect(status().isOk());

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
                .andExpect(status().isOk());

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
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/onboarding/sessions/{id}/stage3/complete", sessionId))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage4", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "expectedAnnualTurnover": 50000000.00,
                                  "primaryTransactionCountries": ["Netherlands", "Germany"],
                                  "sourceOfFunds": "Commercial road freight revenue generated within the European Union.",
                                  "privacyNoticeAcknowledged": true,
                                  "dataProcessingConsent": true
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(multipart("/api/onboarding/sessions/{id}/documents/CERTIFICATE_OF_INCORPORATION", sessionId)
                        .file(new MockMultipartFile("file", "cert.pdf", "application/pdf", "%PDF-1.4".getBytes())))
                .andExpect(status().isOk());
        mockMvc.perform(multipart("/api/onboarding/sessions/{id}/documents/IDENTITY_DOCUMENT", sessionId)
                        .file(new MockMultipartFile("file", "id.pdf", "application/pdf", "%PDF-1.4".getBytes())))
                .andExpect(status().isOk());
    }

    private JsonNode awaitCompletedDecision(String sessionId) throws Exception {
        long deadline = System.nanoTime() + 5_000_000_000L;
        JsonNode last = null;
        while (System.nanoTime() < deadline) {
            MvcResult result = mockMvc.perform(get("/api/onboarding/sessions/{id}/decision", sessionId))
                    .andExpect(status().isOk())
                    .andReturn();
            last = objectMapper.readTree(result.getResponse().getContentAsString());
            if (last.get("decision") != null && !last.get("decision").isNull()) {
                return last;
            }
            Thread.sleep(50L);
        }
        throw new AssertionError("Decision did not complete within 5 seconds; last response: " + last);
    }
}
