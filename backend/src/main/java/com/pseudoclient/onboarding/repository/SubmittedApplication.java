package com.pseudoclient.onboarding.repository;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Persisted, read-only snapshot of a submitted onboarding application.
 */
@Entity
@Table(name = "submitted_applications")
public class SubmittedApplication {

    @Id
    @Column(name = "application_reference", length = 32, nullable = false)
    private String applicationReference;

    @Column(nullable = false)
    private String status;

    @Column(nullable = false)
    private LocalDateTime submittedAt;

    @Lob
    @Column(nullable = false)
    private String payloadJson;

    protected SubmittedApplication() {
    }

    public SubmittedApplication(String applicationReference, String status, LocalDateTime submittedAt, String payloadJson) {
        this.applicationReference = applicationReference;
        this.status = status;
        this.submittedAt = submittedAt;
        this.payloadJson = payloadJson;
    }

    public String getApplicationReference() { return applicationReference; }
    public String getStatus() { return status; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public String getPayloadJson() { return payloadJson; }
}
