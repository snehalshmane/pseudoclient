package com.pseudoclient.onboarding.service;

import com.pseudoclient.onboarding.config.OnboardingProperties;
import com.pseudoclient.onboarding.domain.DocumentType;
import com.pseudoclient.onboarding.dto.BankingProfileRequest;
import com.pseudoclient.onboarding.dto.BeneficialOwnerRequest;
import com.pseudoclient.onboarding.dto.ConfirmationResponse;
import com.pseudoclient.onboarding.dto.CorporateEntityRequest;
import com.pseudoclient.onboarding.dto.CreateSessionResponse;
import com.pseudoclient.onboarding.dto.RepresentativeRequest;
import com.pseudoclient.onboarding.exception.OnboardingException;
import com.pseudoclient.onboarding.repository.InMemorySubmittedApplicationStore;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot;
import com.pseudoclient.onboarding.storage.FileStorageService;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OnboardingServiceSubmissionEventTest {

    @Test
    void failedStoreCommitPublishesNoEventAndLeavesSessionUnsubmitted() {
        List<Object> published = new ArrayList<>();
        ApplicationEventPublisher publisher = published::add;
        InMemorySubmittedApplicationStore failingStore = new InMemorySubmittedApplicationStore() {
            @Override
            public void commit(SubmittedSnapshot snapshot) {
                throw new IllegalStateException("simulated store failure");
            }
        };

        OnboardingService service = newService(failingStore, publisher);
        String sessionId = completeStagesThroughDocuments(service);

        assertThatThrownBy(() -> service.submit(sessionId))
                .isInstanceOf(OnboardingException.class)
                .satisfies(ex -> {
                    OnboardingException onboardingException = (OnboardingException) ex;
                    assertThat(onboardingException.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
                    assertThat(onboardingException.getMessage())
                            .isEqualTo("Submission failed due to a temporary system error. Retry submitting the application.");
                });

        assertThat(published).isEmpty();
        assertThat(service.getSession(sessionId).status().name()).isEqualTo("IN_PROGRESS");
        assertThat(service.getSession(sessionId).readOnly()).isFalse();
    }

    @Test
    void successfulStoreCommitPublishesOneEventWithSubmittedStatusAndReferenceAfterCommit() {
        List<Object> published = new ArrayList<>();
        List<Boolean> committedWhenPublished = new ArrayList<>();
        InMemorySubmittedApplicationStore store = new InMemorySubmittedApplicationStore();
        ApplicationEventPublisher publisher = event -> {
            published.add(event);
            String reference = ((com.pseudoclient.onboarding.events.ApplicationSubmittedEvent) event).applicationReference();
            committedWhenPublished.add(store.findByApplicationReference(reference).isPresent());
        };

        OnboardingService service = newService(store, publisher);
        String sessionId = completeStagesThroughDocuments(service);

        ConfirmationResponse confirmation = service.submit(sessionId);

        assertThat(confirmation.applicationStatus()).isEqualTo("Submitted for compliance review");
        assertThat(confirmation.readOnly()).isTrue();
        assertThat(published).hasSize(1);
        assertThat(committedWhenPublished).containsExactly(true);
        var event = (com.pseudoclient.onboarding.events.ApplicationSubmittedEvent) published.get(0);
        assertThat(event.applicationReference()).isEqualTo(confirmation.applicationReference())
                .matches("^PC-EU-\\d{4}-\\d{6}$");
        assertThat(event.incomingStatus()).isEqualTo("Submitted for compliance review");
        assertThat(event.triggerTimestamp()).matches("^\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}$");
        assertThat(store.count()).isEqualTo(1);
    }

    @Test
    void validationFailurePublishesNoEventAndCommitsNoSnapshot() {
        List<Object> published = new ArrayList<>();
        InMemorySubmittedApplicationStore store = new InMemorySubmittedApplicationStore();
        OnboardingService service = newService(store, published::add);
        String sessionId = service.createSession().sessionId();
        service.updateStage1(sessionId, corporateRequest());

        assertThatThrownBy(() -> service.submit(sessionId))
                .isInstanceOf(OnboardingException.class)
                .satisfies(ex -> assertThat(((OnboardingException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        assertThat(published).isEmpty();
        assertThat(store.count()).isZero();
    }

    private OnboardingService newService(InMemorySubmittedApplicationStore store,
                                         ApplicationEventPublisher publisher) {
        OnboardingProperties properties = new OnboardingProperties(
                new OnboardingProperties.Storage(
                        Path.of("target", "test-uploads", "event-unit").toString(), 10485760L),
                new OnboardingProperties.Session(120));
        FileStorageService fileStorageService = new FileStorageService(properties);
        return new OnboardingService(new InMemoryOnboardingSessionStore(properties, fileStorageService),
                fileStorageService, store, new ApplicationReferenceGenerator(), publisher);
    }

    private String completeStagesThroughDocuments(OnboardingService service) {
        CreateSessionResponse created = service.createSession();
        String sessionId = created.sessionId();
        service.updateStage1(sessionId, corporateRequest());
        service.updateStage2(sessionId, new RepresentativeRequest(
                "Clara Lindholm", "Managing Director", "14/06/1984", "German",
                "Keizersgracht 400", "1016 GC", "Amsterdam", "Netherlands",
                "c.lindholm@nordicfreight.example", "+31 20 555 0148"));
        service.addBeneficialOwner(sessionId, new BeneficialOwnerRequest(
                "Henrik Lindholm", "22/03/1978", "Dutch", "Netherlands",
                new BigDecimal("60.00"), "No"));
        service.completeStage3(sessionId);
        service.updateStage4(sessionId, new BankingProfileRequest(
                new BigDecimal("12500000.00"), List.of("Netherlands", "Germany"),
                "Commercial freight revenue in the European Union.", true, true));
        MockMultipartFile cert = new MockMultipartFile(
                "file", "cert.pdf", "application/pdf", "%PDF-1.4".getBytes());
        MockMultipartFile id = new MockMultipartFile(
                "file", "id.pdf", "application/pdf", "%PDF-1.4".getBytes());
        service.uploadDocument(sessionId, DocumentType.CERTIFICATE_OF_INCORPORATION, cert);
        service.uploadDocument(sessionId, DocumentType.IDENTITY_DOCUMENT, id);
        return sessionId;
    }

    private CorporateEntityRequest corporateRequest() {
        return new CorporateEntityRequest(
                "Nordic Freight Holdings B.V.", null, "Besloten Vennootschap (B.V.)", "Netherlands",
                "KVK 90000123", null, "NL800000001B01", "Herengracht 250", "1016 BV",
                "Amsterdam", "Netherlands", "49.41 — Freight transport by road (NACE Rev. 2.1)");
    }
}
