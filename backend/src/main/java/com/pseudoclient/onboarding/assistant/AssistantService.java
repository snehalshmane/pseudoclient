package com.pseudoclient.onboarding.assistant;

import com.pseudoclient.onboarding.domain.OnboardingSession;
import com.pseudoclient.onboarding.dto.AssistantConsentRequest;
import com.pseudoclient.onboarding.dto.AssistantInterfaceStateRequest;
import com.pseudoclient.onboarding.dto.SessionResponse;
import com.pseudoclient.onboarding.exception.OnboardingException;
import com.pseudoclient.onboarding.service.InMemoryOnboardingSessionStore;
import com.pseudoclient.onboarding.storage.FileStorageService;
import com.pseudoclient.onboarding.storage.StoredFile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.Set;
import java.util.UUID;

@Service
public class AssistantService {

    private final InMemoryOnboardingSessionStore sessionStore;
    private final FileStorageService fileStorageService;
    private final ExtractionJobService extractionJobService;

    public AssistantService(InMemoryOnboardingSessionStore sessionStore,
                            FileStorageService fileStorageService,
                            ExtractionJobService extractionJobService) {
        this.sessionStore = sessionStore;
        this.fileStorageService = fileStorageService;
        this.extractionJobService = extractionJobService;
    }

    public SessionResponse getState(String sessionId) {
        return SessionResponse.from(requireActiveSession(sessionId));
    }

    public SessionResponse updateInterfaceState(String sessionId, AssistantInterfaceStateRequest request) {
        OnboardingSession session = requireActiveSession(sessionId);
        String state = request.assistantInterfaceState();
        if (!Set.of("Open", "Minimised", "Closed").contains(state)) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "Assistant interface state must be Open, Minimised, or Closed.");
        }
        synchronized (session) {
            session.setAssistantInterfaceState(state);
            session.touch();
        }
        return SessionResponse.from(session);
    }

    public SessionResponse updateConsent(String sessionId, AssistantConsentRequest request) {
        OnboardingSession session = requireActiveSession(sessionId);
        if (!request.privacyNoticeAcknowledged()) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "In-assistant privacy notice acknowledgement missing.");
        }
        if (!request.automatedExtractionConsent()) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "Automated document extraction consent missing.");
        }
        synchronized (session) {
            session.setAssistantPrivacyAcknowledged(true);
            session.setAssistantExtractionConsent(true);
            session.setExtractionProgressStatus("Idle");
            session.touch();
        }
        return SessionResponse.from(session);
    }

    public SessionResponse uploadDocument(String sessionId, MultipartFile file) {
        OnboardingSession session = requireActiveSession(sessionId);
        if (!session.isAssistantPrivacyAcknowledged()) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "In-assistant privacy notice acknowledgement missing.");
        }
        if (!session.isAssistantExtractionConsent()) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "Automated document extraction consent missing.");
        }
        // Validate format, signature, and size before acquiring the lock or changing state.
        fileStorageService.validateForAssistant(file);
        if (!session.getExtractionLock().compareAndSet(false, true)) {
            throw new OnboardingException(HttpStatus.CONFLICT,
                    "Concurrent document extraction attempt blocked.");
        }

        StoredFile stored;
        try {
            stored = fileStorageService.storeForAssistant(sessionId, file);
        } catch (RuntimeException ex) {
            session.getExtractionLock().set(false);
            throw ex;
        }

        String uploadId = UUID.randomUUID().toString();
        synchronized (session) {
            session.setActiveUploadId(uploadId);
            session.setExtractionProgressStatus("Reading document");
            session.setExtractionDurationSeconds(null);
            session.setDetectedDocumentType(null);
            session.setCarryOverStatus(null);
            session.setExtractionErrorMessage(null);
            session.getPopulatedFieldsSummary().clear();
            session.getConversationHistory().add("Document received. Reading document details now.");
            session.touch();
        }
        extractionJobService.start(session, uploadId, stored);
        return SessionResponse.from(session);
    }

    public SessionResponse pollUpload(String sessionId, String uploadId) {
        OnboardingSession session = requireActiveSession(sessionId);
        synchronized (session) {
            if (uploadId == null || !uploadId.equals(session.getActiveUploadId())) {
                throw new OnboardingException(HttpStatus.NOT_FOUND,
                        "Onboarding session not found or has expired.");
            }
            return SessionResponse.from(session);
        }
    }

    private OnboardingSession requireActiveSession(String sessionId) {
        OnboardingSession session = sessionStore.find(sessionId)
                .orElseThrow(() -> new OnboardingException(HttpStatus.NOT_FOUND,
                        "Onboarding session not found or has expired."));
        if (!session.isAuthenticatedOnEntry()) {
            throw new OnboardingException(HttpStatus.UNAUTHORIZED,
                    "Unauthenticated access to onboarding assistant rejected.");
        }
        if (session.isSubmitted()) {
            throw new OnboardingException(HttpStatus.CONFLICT,
                    "Assistant update blocked on submitted application.");
        }
        return session;
    }
}
