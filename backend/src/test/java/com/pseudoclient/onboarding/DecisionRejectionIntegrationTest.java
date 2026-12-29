package com.pseudoclient.onboarding;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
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
        "pseudoclient.storage.upload-dir=target/test-uploads-rejection",
        "spring.datasource.url=jdbc:h2:mem:pseudoclient-rejection-test;DB_CLOSE_DELAY=-1",
        "pseudoclient.decision.policy.prohibited-nace-codes=19.20",
        "pseudoclient.decision.policy.sanctioned-high-risk-countries=Iran,North Korea"
})
@AutoConfigureMockMvc
class DecisionRejectionIntegrationTest {

    private static final String SINGLE_UI =
            "Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules.";
    private static final String MULTI_UI =
            "Your corporate client onboarding application has been rejected. Review the listed policy reasons.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void incorporationOnlyFailureCommitsRejectedWithoutCustomerIdAndStaysReadOnly() throws Exception {
        String sessionId = createSession();
        completeStages(sessionId, "Switzerland", "Netherlands",
                "49.41 — Freight transport by road (NACE Rev. 2.1)", "50000000.00",
                List.of("Netherlands", "Germany"), "No", false);

        String reference = submit(sessionId);
        JsonNode body = awaitCompletedDecision(sessionId);

        assertRejectedEnvelope(body, reference);
        assertFailedRulesOnly(body.get("decision").get("ruleOutcomes"), List.of("POL-01"));
        assertThat(body.get("uiMessage").asText()).isEqualTo(SINGLE_UI);
        assertThat(body.get("backendMessage").asText())
                .isEqualTo("Application rejected under automated policy rule POL-01.");
        assertThat(outcome(body, "POL-01").get("failureReason").asText())
                .isEqualTo("Country of incorporation 'Switzerland' is not in the configured EU member states list.");
        assertThat(body.toString()).doesNotContain("PC-CUST");

        assertRecordImmutableAcrossReads(sessionId, body);
        mockMvc.perform(delete("/api/onboarding/sessions/{id}", sessionId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/onboarding/sessions/{id}/decision", sessionId))
                .andExpect(status().isNotFound());
    }

    @Test
    void sanctionedTransactionCountriesProduceSinglePol05RejectionWithAllViolatingCountries() throws Exception {
        String sessionId = createSession();
        completeStages(sessionId, "Netherlands", "Netherlands",
                "49.41 — Freight transport by road (NACE Rev. 2.1)", "50000000.00",
                List.of("Germany", "Iran", "North Korea"), "No", false);

        String reference = submit(sessionId);
        JsonNode json = awaitCompletedDecision(sessionId);

        assertRejectedEnvelope(json, reference);
        assertFailedRulesOnly(json.get("decision").get("ruleOutcomes"), List.of("POL-05"));
        assertThat(json.get("uiMessage").asText()).isEqualTo(SINGLE_UI);
        assertThat(json.get("backendMessage").asText())
                .isEqualTo("Application rejected under automated policy rule POL-05.");
        assertThat(outcome(json, "POL-05").get("failureReason").asText())
                .isEqualTo("Primary transaction countries on the sanctioned and high-risk jurisdiction list: Iran, North Korea.");
        assertThat(json.toString()).doesNotContain("PC-CUST");
    }

    @Test
    void configuredProhibitedNaceCodeProducesSinglePol04Rejection() throws Exception {
        String sessionId = createSession();
        completeStages(sessionId, "Netherlands", "Netherlands",
                "19.20 — Manufacture of refined petroleum products (NACE Rev. 2.1)", "50000000.00",
                List.of("Netherlands", "Germany"), "No", false);

        String reference = submit(sessionId);
        JsonNode json = awaitCompletedDecision(sessionId);

        assertRejectedEnvelope(json, reference);
        assertFailedRulesOnly(json.get("decision").get("ruleOutcomes"), List.of("POL-04"));
        assertThat(json.get("uiMessage").asText()).isEqualTo(SINGLE_UI);
        assertThat(json.get("backendMessage").asText())
                .isEqualTo("Application rejected under automated policy rule POL-04.");
        assertThat(outcome(json, "POL-04").get("failureReason").asText()).contains("19.20");
    }

    @Test
    void multiRuleFailureViaRealSubmitCommitsRejectedWithEveryReasonAndExactMultiMessages() throws Exception {
        String sessionId = createSession();
        completeStages(sessionId, "Switzerland", "Netherlands",
                "49.41 — Freight transport by road (NACE Rev. 2.1)", "75000000.00",
                List.of("Netherlands", "Germany"), "Yes", true);

        String reference = submit(sessionId);
        JsonNode json = awaitCompletedDecision(sessionId);

        assertRejectedEnvelope(json, reference);
        assertFailedRulesOnly(json.get("decision").get("ruleOutcomes"), List.of("POL-01", "POL-02", "POL-03"));
        assertThat(json.get("uiMessage").asText()).isEqualTo(MULTI_UI);
        assertThat(json.get("backendMessage").asText())
                .isEqualTo("Application rejected on multiple automated policy rules.");
        assertThat(outcome(json, "POL-01").get("failureReason").asText()).contains("Switzerland");
        assertThat(outcome(json, "POL-02").get("failureReason").asText()).contains("PEP");
        assertThat(outcome(json, "POL-03").get("failureReason").asText()).contains("75,000,000.00");
        assertThat(json.toString()).doesNotContain("PC-CUST");

        assertRecordImmutableAcrossReads(sessionId, json);
        mockMvc.perform(get("/api/onboarding/sessions/{id}", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.corporateEntity.countryOfIncorporation").value("Switzerland"))
                .andExpect(jsonPath("$.bankingProfile.expectedAnnualTurnover").value(75000000.00));
    }

    private void assertRejectedEnvelope(JsonNode json, String reference) {
        assertThat(json.get("applicationReference").asText()).isEqualTo(reference);
        assertThat(json.get("applicationStatus").asText()).isEqualTo("Rejected");
        assertThat(json.get("evaluationState").asText()).isEqualTo("Completed");
        assertThat(json.get("corporateCustomerIdentifier").isNull()).isTrue();
        assertThat(json.get("decisionTimestamp").asText()).matches("^\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}$");

        JsonNode decision = json.get("decision");
        assertThat(decision).isNotNull();
        assertThat(decision.get("decisionRecordIdentifier").asText()).matches("^PC-DEC-\\d{4}-\\d{6}$");
        assertThat(decision.get("applicationReference").asText()).isEqualTo(reference);
        assertThat(decision.get("decisionOutcome").asText()).isEqualTo("Rejected");
        assertThat(decision.get("decisionMode").asText()).isEqualTo("Fully automated");
        assertThat(decision.get("corporateCustomerIdentifier").isNull()).isTrue();
        assertThat(decision.get("decisionTimestamp").asText()).isEqualTo(json.get("decisionTimestamp").asText());
        assertThat(decision.get("evaluationDurationSeconds").asText()).matches("^\\d+\\.\\d{2}$");
        assertThat(decision.get("recordLockStatus").asText()).isEqualTo("Read-only");
        assertThat(decision.get("ruleOutcomes")).hasSize(6);
        for (int i = 0; i < 6; i++) {
            assertThat(decision.get("ruleOutcomes").get(i).get("ruleIdentifier").asText())
                    .isEqualTo(String.format("POL-%02d", i + 1));
        }
    }

    private void assertFailedRulesOnly(JsonNode outcomes, List<String> expectedFailedIds) {
        List<String> failed = new java.util.ArrayList<>();
        for (JsonNode outcome : outcomes) {
            if ("Fail".equals(outcome.get("ruleResult").asText())) {
                failed.add(outcome.get("ruleIdentifier").asText());
                assertThat(outcome.get("failureReason").asText()).isNotBlank();
                assertThat(outcome.get("ruleName").asText()).isNotBlank();
            } else {
                assertThat(outcome.get("ruleResult").asText()).isEqualTo("Pass");
                assertThat(outcome.get("failureReason").isNull()).isTrue();
            }
        }
        assertThat(failed).containsExactlyElementsOf(expectedFailedIds);
    }

    private void assertRecordImmutableAcrossReads(String sessionId, JsonNode first) throws Exception {
        MvcResult second = mockMvc.perform(get("/api/onboarding/sessions/{id}/decision", sessionId))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(second.getResponse().getContentAsString())
                .get("decision").get("decisionRecordIdentifier").asText())
                .isEqualTo(first.get("decision").get("decisionRecordIdentifier").asText());

        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage1", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "legalName": "Attempted Edit B.V.",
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
                .andExpect(jsonPath("$.message").value("Submitted applications are read-only and cannot be modified."));
    }

    private JsonNode outcome(JsonNode json, String ruleId) {
        for (JsonNode node : json.get("decision").get("ruleOutcomes")) {
            if (ruleId.equals(node.get("ruleIdentifier").asText())) {
                return node;
            }
        }
        throw new AssertionError("Missing rule outcome " + ruleId);
    }

    private String createSession() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/onboarding/sessions"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(created.getResponse().getContentAsString()).get("sessionId").asText();
    }

    private String submit(String sessionId) throws Exception {
        MvcResult submitted = mockMvc.perform(post("/api/onboarding/sessions/{id}/submit", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationStatus").value("Submitted for compliance review"))
                .andExpect(jsonPath("$.readOnly").value(true))
                .andReturn();
        return objectMapper.readTree(submitted.getResponse().getContentAsString())
                .get("applicationReference").asText();
    }

    private void completeStages(String sessionId, String incorporationCountry, String registeredCountry,
                                String naceCode, String turnover, List<String> transactionCountries,
                                String pepDeclaration, boolean addSecondPepOwner) throws Exception {
        String stage1 = objectMapper.writeValueAsString(new java.util.LinkedHashMap<>(java.util.Map.of(
                "legalName", "Nordic Freight Holdings B.V.",
                "legalForm", "Besloten Vennootschap (B.V.)",
                "countryOfIncorporation", incorporationCountry,
                "companyRegistrationNumber", "KVK 90000123",
                "vatNumber", "NL800000001B01",
                "registeredStreetAddress", "Herengracht 250",
                "registeredPostalCode", "1016 BV",
                "registeredCity", "Amsterdam",
                "registeredCountry", registeredCountry,
                "naceCode", naceCode)));
        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage1", sessionId)
                        .contentType(MediaType.APPLICATION_JSON).content(stage1))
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

        String bo1 = """
                {
                  "fullLegalName": "Henrik Lindholm",
                  "dateOfBirth": "22/03/1978",
                  "nationality": "Dutch",
                  "countryOfResidence": "Netherlands",
                  "ownershipPercentage": 60.00,
                  "pepDeclaration": "%s"
                }
                """.formatted(pepDeclaration);
        mockMvc.perform(post("/api/onboarding/sessions/{id}/stage3/beneficial-owners", sessionId)
                        .contentType(MediaType.APPLICATION_JSON).content(bo1))
                .andExpect(status().isCreated());
        if (addSecondPepOwner) {
            mockMvc.perform(post("/api/onboarding/sessions/{id}/stage3/beneficial-owners", sessionId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "fullLegalName": "Sara Vermeulen",
                                      "dateOfBirth": "11/05/1982",
                                      "nationality": "Belgian",
                                      "countryOfResidence": "Belgium",
                                      "ownershipPercentage": 30.00,
                                      "pepDeclaration": "No"
                                    }
                                    """))
                    .andExpect(status().isCreated());
        }
        mockMvc.perform(post("/api/onboarding/sessions/{id}/stage3/complete", sessionId))
                .andExpect(status().isOk());

        String stage4 = objectMapper.writeValueAsString(java.util.Map.of(
                "expectedAnnualTurnover", new java.math.BigDecimal(turnover),
                "primaryTransactionCountries", transactionCountries,
                "sourceOfFunds", "Commercial road freight revenue generated within the European Union.",
                "privacyNoticeAcknowledged", true,
                "dataProcessingConsent", true));
        mockMvc.perform(put("/api/onboarding/sessions/{id}/stage4", sessionId)
                        .contentType(MediaType.APPLICATION_JSON).content(stage4))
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
