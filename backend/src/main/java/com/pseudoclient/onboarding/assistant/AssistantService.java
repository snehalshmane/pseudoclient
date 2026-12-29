package com.pseudoclient.onboarding.assistant;

import com.pseudoclient.onboarding.domain.OnboardingSession;
import com.pseudoclient.onboarding.domain.UploadedDocument;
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

import java.time.Instant;
import java.util.Set;

@Service
public class AssistantService {

    private final InMemoryOnboardingSessionStore sessionStore;
    private final FileStorageService fileStorageService;

    public AssistantService(InMemoryOnboardingSessionStore sessionStore,
                            FileStorageService fileStorageService) {
        this.sessionStore = sessionStore;
        this.fileStorageService = fileStorageService;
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
        session.setAssistantInterfaceState(state);
        session.touch();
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
        session.setAssistantPrivacyAcknowledged(true);
        session.setAssistantExtractionConsent(true);
        session.setExtractionProgressStatus("Idle");
        session.touch();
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
        if (session.getExtractionLock().get()) {
            throw new OnboardingException(HttpStatus.CONFLICT,
                    "Wait until the current document finishes reading before uploading another file.");
        }

        session.getExtractionLock().set(true);
        try {
            session.setExtractionProgressStatus("Reading document");
            StoredFile stored = fileStorageService.store(sessionId, file);
            UploadedDocument upload = new UploadedDocument();
            upload.setOriginalFileName(stored.originalFileName());
            upload.setStoredFileName(stored.storedFileName());
            upload.setContentType(stored.contentType());
            upload.setSizeBytes(stored.sizeBytes());
            upload.setUploadedAt(Instant.now());
            upload.setVerified(true);
            upload.setDetectedDocumentType("Pending identification");
            upload.setStageFiveCarryOverStatus("Not carried forward");
            session.getAssistantUploads().add(upload);
            session.setExtractionProgressStatus("Completed");
            session.getConversationHistory().add("Document received. Reading document details now.");
            session.touch();
            return SessionResponse.from(session);
        } finally {
            session.getExtractionLock().set(false);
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
                    "Submitted applications are read-only and cannot be updated by the assistant.");
        }
        return session;
    }
}
