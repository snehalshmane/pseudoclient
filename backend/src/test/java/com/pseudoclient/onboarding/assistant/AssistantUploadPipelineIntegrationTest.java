package com.pseudoclient.onboarding.assistant;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pseudoclient.onboarding.domain.CorporateEntity;
import com.pseudoclient.onboarding.domain.SessionStatus;
import com.pseudoclient.onboarding.service.InMemoryOnboardingSessionStore;
import com.pseudoclient.onboarding.storage.FileStorageService;
import org.junit.jupiter.api.BeforeEach;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "pseudoclient.storage.upload-dir=target/assistant-pipeline-test-uploads",
        "spring.datasource.url=jdbc:h2:mem:assistant-pipeline-test;DB_CLOSE_DELAY=-1",
        "pseudoclient.assistant.openrouter.extraction-timeout-seconds=0.20"
})
@AutoConfigureMockMvc
class AssistantUploadPipelineIntegrationTest {

    private static final int MAX_BYTES = 10 * 1024 * 1024;
    private static final byte[] PDF_HEADER = "%PDF-1.4\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
    private static final byte[] JPEG_HEADER = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
    private static final byte[] PNG_HEADER = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
    private static final Pattern TWO_DECIMALS = Pattern.compile("^\\d+\\.\\d{2}$");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InMemoryOnboardingSessionStore sessionStore;

    @Autowired
    private FileStorageService fileStorageService;

    @MockBean
    private PdfTextExtractor pdfTextExtractor;

    @MockBean
    private OcrTextExtractor ocrTextExtractor;

    @MockBean
    private LlmDocumentMapper llmDocumentMapper;

    @BeforeEach
    void resetMocks() {
        reset(pdfTextExtractor, ocrTextExtractor, llmDocumentMapper);
    }

    @Test
    void acceptsExactTenMegabyteFileAndRejectsOneByteOverWithoutMutation() throws Exception {
        String sessionId = createConsentedSession();
        stubCertificateMapping();

        JsonNode upload = upload(sessionId, pdf(MAX_BYTES), null);
        assertThat(upload.get("extractionProgressStatus").asText()).isEqualTo("Reading document");
        JsonNode done = awaitTerminal(sessionId, upload.get("activeUploadId").asText());
        assertThat(done.get("extractionProgressStatus").asText()).isEqualTo("Completed");

        String freshSession = createConsentedSession();
        JsonNode before = getState(freshSession);
        mockMvc.perform(multipart("/api/assistant/sessions/{id}/uploads", freshSession)
                        .file(pdf(MAX_BYTES + 1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Assistant rejected file exceeding 10 MB."));
        assertThat(getState(freshSession)).isEqualTo(before);
        assertNoTempExtractionDirs(freshSession);
    }

    @Test
    void rejectsInvalidExtensionContentTypeAndMismatchedSignatureWithoutMutation() throws Exception {
        String sessionId = createConsentedSession();
        JsonNode before = getState(sessionId);
        List<MockMultipartFile> invalid = List.of(
                new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes()),
                new MockMultipartFile("file", "fake.pdf", "text/plain", PDF_HEADER),
                new MockMultipartFile("file", "fake.png", "image/png", "not a png".getBytes()),
                new MockMultipartFile("file", "fake.jpg", "image/jpeg", PDF_HEADER));

        for (MockMultipartFile file : invalid) {
            mockMvc.perform(multipart("/api/assistant/sessions/{id}/uploads", sessionId).file(file))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Assistant rejected unsupported file format."));
        }
        assertThat(getState(sessionId)).isEqualTo(before);
        assertThat(sessionStore.find(sessionId).orElseThrow().getExtractionLock().get()).isFalse();
        assertNoTempExtractionDirs(sessionId);
    }

    @Test
    void acceptsSupportedPdfJpegAndPngFormats() throws Exception {
        when(ocrTextExtractor.supports("jpg")).thenReturn(true);
        when(ocrTextExtractor.supports("jpeg")).thenReturn(true);
        when(ocrTextExtractor.supports("png")).thenReturn(true);
        when(ocrTextExtractor.extract(any(), anyString(), any()))
                .thenReturn(new DocumentTextExtractor.ExtractionResult(
                        "Scanned identity document of a corporate representative", true, "tesseract-image"));
        stubCertificateMapping();

        List<MockMultipartFile> valid = List.of(
                pdf(1024),
                new MockMultipartFile("file", "identity.jpg", "image/jpeg", JPEG_HEADER),
                new MockMultipartFile("file", "identity.jpeg", "image/jpeg", JPEG_HEADER),
                new MockMultipartFile("file", "identity.png", "image/png", PNG_HEADER));
        for (MockMultipartFile file : valid) {
            String sessionId = createConsentedSession();
            JsonNode upload = upload(sessionId, file, null);
            JsonNode done = awaitTerminal(sessionId, upload.get("activeUploadId").asText());
            assertThat(done.get("extractionProgressStatus").asText()).isEqualTo("Completed");
            assertThat(done.get("extractionDurationSeconds").asText()).matches(TWO_DECIMALS);
        }
    }

    @Test
    void blocksSubmittedSessionUploadWithExactMessagesAndNoMutation() throws Exception {
        String sessionId = createConsentedSession();
        var session = sessionStore.find(sessionId).orElseThrow();
        session.setStatus(SessionStatus.SUBMITTED_FOR_COMPLIANCE_REVIEW);
        int historySize = session.getConversationHistory().size();
        int uploadCount = session.getAssistantUploads().size();
        String progress = session.getExtractionProgressStatus();

        mockMvc.perform(multipart("/api/assistant/sessions/{id}/uploads", sessionId).file(pdf(512)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Assistant update blocked on submitted application."));

        assertThat(session.getConversationHistory()).hasSize(historySize);
        assertThat(session.getAssistantUploads()).hasSize(uploadCount);
        assertThat(session.getExtractionProgressStatus()).isEqualTo(progress);
    }

    @Test
    void blocksConcurrentUploadInOneSessionWhileAllowingAnotherSession() throws Exception {
        CountDownLatch firstStarted = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        stubCertificateMapping();
        when(llmDocumentMapper.map(anyString())).thenAnswer(invocation -> {
            firstStarted.countDown();
            releaseFirst.await(10, TimeUnit.SECONDS);
            return certificateMapping();
        });

        String sessionA = createConsentedSession();
        String sessionB = createConsentedSession();
        JsonNode firstUpload = upload(sessionA, pdf(512), null);
        assertThat(firstStarted.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(firstUpload.get("extractionProgressStatus").asText()).isEqualTo("Reading document");

        mockMvc.perform(multipart("/api/assistant/sessions/{id}/uploads", sessionA).file(pdf(512)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Concurrent document extraction attempt blocked."));

        JsonNode secondSessionUpload = upload(sessionB, pdf(512), null);
        assertThat(secondSessionUpload.get("extractionProgressStatus").asText()).isEqualTo("Reading document");

        releaseFirst.countDown();
        assertThat(awaitTerminal(sessionA, firstUpload.get("activeUploadId").asText())
                .get("extractionProgressStatus").asText()).isEqualTo("Completed");
        assertThat(awaitTerminal(sessionB, secondSessionUpload.get("activeUploadId").asText())
                .get("extractionProgressStatus").asText()).isEqualTo("Completed");
        assertNoTempExtractionDirs(sessionA);
        assertNoTempExtractionDirs(sessionB);
    }

    @Test
    void timeoutReports30000ReleasesLockPreservesFieldsAndAllowsRetry() throws Exception {
        CountDownLatch blocked = new CountDownLatch(1);
        stubCertificateMapping();
        when(llmDocumentMapper.map(anyString())).thenAnswer(invocation -> {
            blocked.await();
            return certificateMapping();
        });
        String sessionId = createConsentedSession();
        setCorporateEntity(sessionId);
        JsonNode before = getState(sessionId);

        JsonNode upload = upload(sessionId, pdf(512), null);
        JsonNode timedOut = awaitTerminal(sessionId, upload.get("activeUploadId").asText());

        blocked.countDown();
        assertThat(timedOut.get("extractionProgressStatus").asText()).isEqualTo("Timed out");
        assertThat(timedOut.get("extractionDurationSeconds").asText()).isEqualTo("300.00");
        assertThat(timedOut.get("extractionErrorMessage").asText())
                .isEqualTo("Document extraction timed out after 300 seconds.");
        assertThat(timedOut.get("corporateEntity")).isEqualTo(before.get("corporateEntity"));
        assertThat(timedOut.get("assistantUploads")).isEmpty();
        assertThat(sessionStore.find(sessionId).orElseThrow().getExtractionLock().get()).isFalse();
        assertNoTempExtractionDirs(sessionId);

        // Retry succeeds after the timer released the lock.
        org.mockito.Mockito.doReturn(certificateMapping()).when(llmDocumentMapper).map(anyString());
        JsonNode retry = upload(sessionId, pdf(512), null);
        assertThat(awaitTerminal(sessionId, retry.get("activeUploadId").asText())
                .get("extractionProgressStatus").asText()).isEqualTo("Completed");
    }

    @Test
    void systemFailurePreservesStateReleasesLockAndAllowsRetry() throws Exception {
        String sessionId = createConsentedSession();
        setCorporateEntity(sessionId);
        stubCertificateMapping();
        when(llmDocumentMapper.map(anyString())).thenThrow(new LlmMappingException("OpenRouter credentials unavailable."));
        JsonNode before = getState(sessionId);

        JsonNode upload = upload(sessionId, pdf(512), null);
        JsonNode failed = awaitTerminal(sessionId, upload.get("activeUploadId").asText());

        assertThat(failed.get("extractionProgressStatus").asText()).isEqualTo("Failed");
        assertThat(failed.get("extractionErrorMessage").asText())
                .isEqualTo("Document extraction failed due to system error.");
        assertThat(failed.get("corporateEntity")).isEqualTo(before.get("corporateEntity"));
        assertThat(failed.get("conversationHistory").size())
                .isEqualTo(before.get("conversationHistory").size() + 1);
        assertThat(before.get("conversationHistory")).isEmpty();
        assertThat(failed.get("conversationHistory").get(0).asText())
                .isEqualTo("Document received. Reading document details now.");
        assertThat(failed.get("assistantUploads")).isEqualTo(before.get("assistantUploads"));
        assertThat(sessionStore.find(sessionId).orElseThrow().getExtractionLock().get()).isFalse();
        assertNoTempExtractionDirs(sessionId);

        org.mockito.Mockito.doReturn(certificateMapping()).when(llmDocumentMapper).map(anyString());
        JsonNode retry = upload(sessionId, pdf(512), null);
        assertThat(awaitTerminal(sessionId, retry.get("activeUploadId").asText())
                .get("extractionProgressStatus").asText()).isEqualTo("Completed");
    }

    @Test
    void reportsUnrecognizedAndUnreadableWarningsWithExactBackendMessages() throws Exception {
        String unrecognizedSession = createConsentedSession();
        stubCertificateMapping();
        when(llmDocumentMapper.map(anyString()))
                .thenReturn(new LlmDocumentMapper.MappingResult("UNRECOGNIZED", List.of(), "No match"));
        JsonNode first = upload(unrecognizedSession, pdf(512), null);
        JsonNode unrecognized = awaitTerminal(unrecognizedSession, first.get("activeUploadId").asText());
        assertThat(unrecognized.get("extractionProgressStatus").asText()).isEqualTo("Completed with warnings");
        assertThat(unrecognized.get("detectedDocumentType").asText()).isEqualTo("Unrecognised");
        assertThat(unrecognized.get("carryOverStatus").asText()).isEqualTo("Not carried forward");
        assertThat(unrecognized.get("extractionErrorMessage").asText())
                .isEqualTo("Uploaded document type outside onboarding scope.");

        String unreadableSession = createConsentedSession();
        when(pdfTextExtractor.extract(any(), anyString(), any()))
                .thenReturn(new DocumentTextExtractor.ExtractionResult("", false, "pdfbox"));
        JsonNode second = upload(unreadableSession, pdf(512), null);
        JsonNode unreadable = awaitTerminal(unreadableSession, second.get("activeUploadId").asText());
        assertThat(unreadable.get("extractionProgressStatus").asText()).isEqualTo("Completed with warnings");
        assertThat(unreadable.get("extractionErrorMessage").asText())
                .isEqualTo("No readable content extracted from document.");
        assertThat(unreadable.get("carryOverStatus").asText()).isEqualTo("Not carried forward");
        assertNoTempExtractionDirs(unrecognizedSession);
        assertNoTempExtractionDirs(unreadableSession);
    }

    @Test
    void ignoresClientSuppliedDocumentTypeAndReturnsBackendClassificationOnly() throws Exception {
        String sessionId = createConsentedSession();
        stubCertificateMapping();

        JsonNode upload = upload(sessionId, pdf(512), "ARTICLES_OF_ASSOCIATION");
        JsonNode done = awaitTerminal(sessionId, upload.get("activeUploadId").asText());

        assertThat(done.get("detectedDocumentType").asText()).isEqualTo("Certificate of incorporation");
        assertThat(done.get("assistantUploads").get(0).get("detectedDocumentType").asText())
                .isEqualTo("Certificate of incorporation");
        assertThat(done.get("assistantUploads").get(0).get("type").isNull()).isTrue();
    }

    private String createConsentedSession() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/onboarding/sessions"))
                .andExpect(status().isCreated())
                .andReturn();
        String sessionId = objectMapper.readTree(created.getResponse().getContentAsString()).get("sessionId").asText();
        mockMvc.perform(put("/api/assistant/sessions/{id}/consent", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"privacyNoticeAcknowledged\":true,\"automatedExtractionConsent\":true}"))
                .andExpect(status().isOk());
        return sessionId;
    }

    private void setCorporateEntity(String sessionId) {
        CorporateEntity entity = new CorporateEntity();
        entity.setLegalName("Existing Holdings B.V.");
        entity.setLegalForm("Besloten Vennootschap (B.V.)");
        entity.setCountryOfIncorporation("Netherlands");
        entity.setCompanyRegistrationNumber("12345678");
        entity.setVatNumber("NL123456789B01");
        entity.setRegisteredStreetAddress("Harbour Street 1");
        entity.setRegisteredPostalCode("1011 AB");
        entity.setRegisteredCity("Amsterdam");
        entity.setRegisteredCountry("Netherlands");
        entity.setNaceCode("49.41 — Freight transport by road (NACE Rev. 2.1)");
        sessionStore.find(sessionId).orElseThrow().setCorporateEntity(entity);
    }

    private void stubCertificateMapping() {
        when(pdfTextExtractor.supports("pdf")).thenReturn(true);
        when(pdfTextExtractor.extract(any(), anyString(), any()))
                .thenReturn(new DocumentTextExtractor.ExtractionResult(
                        "Certificate of incorporation Nordic Freight Holdings B.V.", true, "test"));
        when(llmDocumentMapper.map(anyString())).thenReturn(certificateMapping());
    }

    private LlmDocumentMapper.MappingResult certificateMapping() {
        return new LlmDocumentMapper.MappingResult(
                "CERTIFICATE_OF_INCORPORATION",
                List.of(new LlmDocumentMapper.ProposedField(
                        "corporate.legalName", "Nordic Freight Holdings B.V.",
                        new BigDecimal("0.96"), "Heading")),
                null);
    }

    private MockMultipartFile pdf(int sizeBytes) {
        byte[] bytes = new byte[sizeBytes];
        System.arraycopy(PDF_HEADER, 0, bytes, 0, Math.min(PDF_HEADER.length, bytes.length));
        return new MockMultipartFile("file", "certificate.pdf", "application/pdf", bytes);
    }

    private JsonNode upload(String sessionId, MockMultipartFile file, String clientType) throws Exception {
        var builder = multipart("/api/assistant/sessions/{id}/uploads", sessionId).file(file);
        if (clientType != null) {
            builder.param("type", clientType);
        }
        MvcResult result = mockMvc.perform(builder).andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode getState(String sessionId) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/assistant/sessions/{id}/state", sessionId))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode awaitTerminal(String sessionId, String uploadId) throws Exception {
        for (int attempt = 0; attempt < 200; attempt++) {
            MvcResult result = mockMvc.perform(
                            get("/api/assistant/sessions/{id}/uploads/{uploadId}", sessionId, uploadId))
                    .andExpect(status().isOk()).andReturn();
            JsonNode state = objectMapper.readTree(result.getResponse().getContentAsString());
            if (!"Reading document".equals(state.get("extractionProgressStatus").asText())) {
                return state;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("Extraction did not reach a terminal status within the test window.");
    }

    private void assertNoTempExtractionDirs(String sessionId) throws Exception {
        Path sessionDir = fileStorageService.baseDirectory().resolve(sessionId);
        if (Files.exists(sessionDir)) {
            try (java.util.stream.Stream<Path> paths = Files.list(sessionDir)) {
                assertThat(paths.filter(path -> path.getFileName().toString().startsWith("extract-")))
                        .isEmpty();
            }
        }
    }
}
