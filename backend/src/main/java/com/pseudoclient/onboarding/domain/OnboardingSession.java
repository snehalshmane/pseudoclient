package com.pseudoclient.onboarding.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Transient in-memory onboarding session. Never persisted as a draft.
 */
public class OnboardingSession {
    public static final int MAX_BENEFICIAL_OWNERS = 10;
    public static final BigDecimal MIN_OWNERSHIP = new BigDecimal("25.00");
    public static final BigDecimal MAX_OWNERSHIP = new BigDecimal("100.00");

    private final String sessionId;
    private final Instant createdAt;
    private Instant updatedAt;
    private int currentStage = 1;
    private CorporateEntity corporateEntity;
    private AuthorisedRepresentative representative;
    private boolean noNaturalPersonHolds25Percent;
    private final List<BeneficialOwner> beneficialOwners = new ArrayList<>();
    private SeniorManagingOfficial seniorManagingOfficial;
    private BankingProfileConsent bankingProfile;
    private final Map<DocumentType, UploadedDocument> documents = new EnumMap<>(DocumentType.class);
    private SessionStatus status = SessionStatus.IN_PROGRESS;
    private boolean submissionInProgress;
    private String applicationReference;
    private Instant submittedAt;
    private boolean authenticatedOnEntry;
    private String assistantInterfaceState = "Closed";
    private boolean assistantPrivacyAcknowledged;
    private boolean assistantExtractionConsent;
    private final List<String> conversationHistory = new ArrayList<>();
    private final Map<DocumentType, UploadedDocument> assistantDocuments = new EnumMap<>(DocumentType.class);
    private final List<UploadedDocument> assistantUploads = new ArrayList<>();
    private String extractionProgressStatus = "Consent required";
    private String activeUploadId;
    private String extractionDurationSeconds;
    private String detectedDocumentType;
    private String carryOverStatus;
    private String extractionErrorMessage;
    private final List<String> populatedFieldsSummary = new ArrayList<>();
    private final List<String> pendingOverwriteRequests = new ArrayList<>();
    private final List<String> skippedFields = new ArrayList<>();
    private final List<String> assistantFilledFields = new ArrayList<>();
    private final java.util.concurrent.atomic.AtomicBoolean extractionLock =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    public OnboardingSession(String sessionId) {
        this.sessionId = sessionId;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void touch() {
        this.updatedAt = Instant.now();
    }

    public boolean isSubmitted() {
        return status == SessionStatus.SUBMITTED_FOR_COMPLIANCE_REVIEW;
    }

    public BigDecimal combinedOwnership() {
        return beneficialOwners.stream()
                .map(BeneficialOwner::getOwnershipPercentage)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public String getSessionId() { return sessionId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public int getCurrentStage() { return currentStage; }
    public void setCurrentStage(int currentStage) { this.currentStage = currentStage; }
    public CorporateEntity getCorporateEntity() { return corporateEntity; }
    public void setCorporateEntity(CorporateEntity corporateEntity) { this.corporateEntity = corporateEntity; }
    public AuthorisedRepresentative getRepresentative() { return representative; }
    public void setRepresentative(AuthorisedRepresentative representative) { this.representative = representative; }
    public boolean isNoNaturalPersonHolds25Percent() { return noNaturalPersonHolds25Percent; }
    public void setNoNaturalPersonHolds25Percent(boolean noNaturalPersonHolds25Percent) { this.noNaturalPersonHolds25Percent = noNaturalPersonHolds25Percent; }
    public List<BeneficialOwner> getBeneficialOwners() { return beneficialOwners; }
    public SeniorManagingOfficial getSeniorManagingOfficial() { return seniorManagingOfficial; }
    public void setSeniorManagingOfficial(SeniorManagingOfficial seniorManagingOfficial) { this.seniorManagingOfficial = seniorManagingOfficial; }
    public BankingProfileConsent getBankingProfile() { return bankingProfile; }
    public void setBankingProfile(BankingProfileConsent bankingProfile) { this.bankingProfile = bankingProfile; }
    public Map<DocumentType, UploadedDocument> getDocuments() { return documents; }
    public SessionStatus getStatus() { return status; }
    public void setStatus(SessionStatus status) { this.status = status; }
    public boolean isSubmissionInProgress() { return submissionInProgress; }
    public void setSubmissionInProgress(boolean submissionInProgress) { this.submissionInProgress = submissionInProgress; }
    public String getApplicationReference() { return applicationReference; }
    public void setApplicationReference(String applicationReference) { this.applicationReference = applicationReference; }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
    public boolean isAuthenticatedOnEntry() { return authenticatedOnEntry; }
    public void setAuthenticatedOnEntry(boolean authenticatedOnEntry) { this.authenticatedOnEntry = authenticatedOnEntry; }
    public String getAssistantInterfaceState() { return assistantInterfaceState; }
    public void setAssistantInterfaceState(String assistantInterfaceState) { this.assistantInterfaceState = assistantInterfaceState; }
    public boolean isAssistantPrivacyAcknowledged() { return assistantPrivacyAcknowledged; }
    public void setAssistantPrivacyAcknowledged(boolean assistantPrivacyAcknowledged) { this.assistantPrivacyAcknowledged = assistantPrivacyAcknowledged; }
    public boolean isAssistantExtractionConsent() { return assistantExtractionConsent; }
    public void setAssistantExtractionConsent(boolean assistantExtractionConsent) { this.assistantExtractionConsent = assistantExtractionConsent; }
    public List<String> getConversationHistory() { return conversationHistory; }
    public Map<DocumentType, UploadedDocument> getAssistantDocuments() { return assistantDocuments; }
    public List<UploadedDocument> getAssistantUploads() { return assistantUploads; }
    public String getExtractionProgressStatus() { return extractionProgressStatus; }
    public void setExtractionProgressStatus(String extractionProgressStatus) { this.extractionProgressStatus = extractionProgressStatus; }
    public String getActiveUploadId() { return activeUploadId; }
    public void setActiveUploadId(String activeUploadId) { this.activeUploadId = activeUploadId; }
    public String getExtractionDurationSeconds() { return extractionDurationSeconds; }
    public void setExtractionDurationSeconds(String extractionDurationSeconds) { this.extractionDurationSeconds = extractionDurationSeconds; }
    public String getDetectedDocumentType() { return detectedDocumentType; }
    public void setDetectedDocumentType(String detectedDocumentType) { this.detectedDocumentType = detectedDocumentType; }
    public String getCarryOverStatus() { return carryOverStatus; }
    public void setCarryOverStatus(String carryOverStatus) { this.carryOverStatus = carryOverStatus; }
    public String getExtractionErrorMessage() { return extractionErrorMessage; }
    public void setExtractionErrorMessage(String extractionErrorMessage) { this.extractionErrorMessage = extractionErrorMessage; }
    public List<String> getPopulatedFieldsSummary() { return populatedFieldsSummary; }
    public List<String> getPendingOverwriteRequests() { return pendingOverwriteRequests; }
    public List<String> getSkippedFields() { return skippedFields; }
    public List<String> getAssistantFilledFields() { return assistantFilledFields; }
    public java.util.concurrent.atomic.AtomicBoolean getExtractionLock() { return extractionLock; }
}
