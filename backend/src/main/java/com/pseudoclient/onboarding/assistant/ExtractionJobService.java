package com.pseudoclient.onboarding.assistant;


import com.pseudoclient.onboarding.domain.OnboardingSession;
import com.pseudoclient.onboarding.domain.UploadedDocument;
import com.pseudoclient.onboarding.storage.FileStorageService;
import com.pseudoclient.onboarding.storage.StoredFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Runs the complete local-extraction-to-classification pipeline asynchronously
 * and enforces the 300.00-second ceiling with Future.get(300.00, TimeUnit.SECONDS)
 * (expressed in milliseconds for sub-second test scaling). Releases the per-session
 * lock and removes temporary extraction copies on every outcome.
 */
@Service
public class ExtractionJobService {

    private static final Logger log = LoggerFactory.getLogger(ExtractionJobService.class);
    private static final BigDecimal MAX_DURATION_SECONDS = new BigDecimal("300.00");
    private static final String TIMEOUT_BACKEND_MESSAGE = "Document extraction timed out after 300 seconds.";
    private static final String FAILURE_BACKEND_MESSAGE = "Document extraction failed due to system error.";

    private final ExecutorService executor;
    private final List<DocumentTextExtractor> extractors;
    private final LlmDocumentMapper llmMapper;
    private final DocumentClassificationService classificationService;
    private final FileStorageService fileStorageService;
    private final long waitTimeoutMillis;

    public ExtractionJobService(List<DocumentTextExtractor> extractors,
                                LlmDocumentMapper llmMapper,
                                DocumentClassificationService classificationService,
                                FileStorageService fileStorageService,
                                OpenRouterProperties properties) {
        AtomicInteger threadCounter = new AtomicInteger();
        this.executor = Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable, "assistant-extraction-" + threadCounter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
        this.extractors = extractors;
        this.llmMapper = llmMapper;
        this.classificationService = classificationService;
        this.fileStorageService = fileStorageService;
        BigDecimal configured = properties != null && properties.extractionTimeoutSeconds() != null
                ? properties.extractionTimeoutSeconds()
                : MAX_DURATION_SECONDS;
        if (configured.compareTo(BigDecimal.ZERO) <= 0 || configured.compareTo(MAX_DURATION_SECONDS) > 0) {
            configured = MAX_DURATION_SECONDS;
        }
        this.waitTimeoutMillis = configured.movePointRight(3).longValue();
    }

    public void start(OnboardingSession session, String uploadId, StoredFile stored) {
        String sessionId = session.getSessionId();
        long startedAtNanos = System.nanoTime();
        Path storedPath = fileStorageService.storedFilePath(sessionId, stored.storedFileName());
        Path tempDirectory = fileStorageService.temporaryExtractionDirectory(sessionId, uploadId);
        String extension = PdfTextExtractor.extensionOf(stored.originalFileName());

        Future<DocumentClassificationService.ClassificationOutcome> pipeline =
                executor.submit(() -> runPipeline(storedPath, extension, tempDirectory));
        executor.submit(() -> coordinate(session, uploadId, stored, pipeline, tempDirectory, startedAtNanos));
    }

    private DocumentClassificationService.ClassificationOutcome runPipeline(
            Path storedPath, String extension, Path tempDirectory) throws Exception {
        Files.createDirectories(tempDirectory);
        DocumentTextExtractor extractor = extractors.stream()
                .filter(candidate -> candidate.supports(extension))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No local extractor for uploaded file format."));
        DocumentTextExtractor.ExtractionResult extracted = extractor.extract(storedPath, extension, tempDirectory);
        if (extracted == null || !extracted.readable()) {
            return DocumentClassificationService.unreadable();
        }
        LlmDocumentMapper.MappingResult mapping = llmMapper.map(extracted.normalizedText());
        return classificationService.classify(mapping);
    }

    private void coordinate(OnboardingSession session,
                            String uploadId,
                            StoredFile stored,
                            Future<DocumentClassificationService.ClassificationOutcome> pipeline,
                            Path tempDirectory,
                            long startedAtNanos) {
        String status = "Failed";
        String duration = "0.00";
        String detectedType = null;
        String carryOverStatus = "Not carried forward";
        String backendMessage = FAILURE_BACKEND_MESSAGE;
        DocumentClassificationService.ClassificationOutcome outcome = null;
        try {
            outcome = pipeline.get(waitTimeoutMillis, TimeUnit.MILLISECONDS);
            status = outcome.status();
            duration = formatDuration(startedAtNanos);
            detectedType = outcome.displayType();
            carryOverStatus = outcome.carryOverStatus();
            backendMessage = outcome.backendMessage();
        } catch (TimeoutException ex) {
            pipeline.cancel(true);
            status = "Timed out";
            duration = MAX_DURATION_SECONDS.setScale(2, RoundingMode.HALF_UP).toPlainString();
            backendMessage = TIMEOUT_BACKEND_MESSAGE;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            pipeline.cancel(true);
            status = "Timed out";
            duration = MAX_DURATION_SECONDS.setScale(2, RoundingMode.HALF_UP).toPlainString();
            backendMessage = TIMEOUT_BACKEND_MESSAGE;
        } catch (Exception ex) {
            pipeline.cancel(true);
            status = "Failed";
            duration = formatDuration(startedAtNanos);
        } finally {
            boolean applied = false;
            synchronized (session) {
                session.setExtractionProgressStatus(status);
                session.setExtractionDurationSeconds(duration);
                session.setDetectedDocumentType(detectedType);
                session.setCarryOverStatus(carryOverStatus);
                session.setExtractionErrorMessage(backendMessage);
                session.getPopulatedFieldsSummary().clear();
                if (outcome != null) {
                    UploadedDocument upload = new UploadedDocument();
                    upload.setOriginalFileName(stored.originalFileName());
                    upload.setStoredFileName(stored.storedFileName());
                    upload.setContentType(stored.contentType());
                    upload.setSizeBytes(stored.sizeBytes());
                    upload.setUploadedAt(Instant.now());
                    upload.setVerified("Completed".equals(status));
                    upload.setDetectedDocumentType(detectedType);
                    upload.setStageFiveCarryOverStatus(carryOverStatus);
                    session.getAssistantUploads().add(upload);
                    applied = "Completed".equals(status);
                }
                session.getExtractionLock().set(false);
                session.touch();
            }
            fileStorageService.deleteTemporaryExtractionDirectory(session.getSessionId(), uploadId);
            if (!applied) {
                fileStorageService.delete(session.getSessionId(), stored.storedFileName());
            }
            log.info("Assistant extraction completed: sessionId={}, uploadId={}, status={}, durationSeconds={}",
                    session.getSessionId(), uploadId, status, duration);
        }
    }

    private String formatDuration(long startedAtNanos) {
        double elapsed = (System.nanoTime() - startedAtNanos) / 1_000_000_000.0;
        double capped = Math.min(Math.max(elapsed, 0.0), MAX_DURATION_SECONDS.doubleValue());
        return String.format(Locale.ROOT, "%.2f", capped);
    }
}
