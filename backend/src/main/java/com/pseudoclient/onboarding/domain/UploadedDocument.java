package com.pseudoclient.onboarding.domain;

import java.time.Instant;

public class UploadedDocument {
    private DocumentType type;
    private String originalFileName;
    private String storedFileName;
    private String contentType;
    private long sizeBytes;
    private Instant uploadedAt;
    private boolean verified;
    private String detectedDocumentType;
    private String stageFiveCarryOverStatus;

    public DocumentType getType() { return type; }
    public void setType(DocumentType type) { this.type = type; }
    public String getOriginalFileName() { return originalFileName; }
    public void setOriginalFileName(String originalFileName) { this.originalFileName = originalFileName; }
    public String getStoredFileName() { return storedFileName; }
    public void setStoredFileName(String storedFileName) { this.storedFileName = storedFileName; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public long getSizeBytes() { return sizeBytes; }
    public void setSizeBytes(long sizeBytes) { this.sizeBytes = sizeBytes; }
    public Instant getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(Instant uploadedAt) { this.uploadedAt = uploadedAt; }
    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }
    public String getDetectedDocumentType() { return detectedDocumentType; }
    public void setDetectedDocumentType(String detectedDocumentType) { this.detectedDocumentType = detectedDocumentType; }
    public String getStageFiveCarryOverStatus() { return stageFiveCarryOverStatus; }
    public void setStageFiveCarryOverStatus(String stageFiveCarryOverStatus) { this.stageFiveCarryOverStatus = stageFiveCarryOverStatus; }
}
