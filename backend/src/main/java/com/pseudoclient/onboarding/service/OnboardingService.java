package com.pseudoclient.onboarding.service;

import com.pseudoclient.onboarding.domain.AuthorisedRepresentative;
import com.pseudoclient.onboarding.domain.BankingProfileConsent;
import com.pseudoclient.onboarding.domain.BeneficialOwner;
import com.pseudoclient.onboarding.domain.CorporateEntity;
import com.pseudoclient.onboarding.domain.DocumentType;
import com.pseudoclient.onboarding.domain.OnboardingSession;
import com.pseudoclient.onboarding.domain.SeniorManagingOfficial;
import com.pseudoclient.onboarding.domain.SessionStatus;
import com.pseudoclient.onboarding.domain.UploadedDocument;
import com.pseudoclient.onboarding.dto.BankingProfileRequest;
import com.pseudoclient.onboarding.dto.BeneficialOwnerRequest;
import com.pseudoclient.onboarding.dto.ConfirmationResponse;
import com.pseudoclient.onboarding.dto.CorporateEntityRequest;
import com.pseudoclient.onboarding.dto.CreateSessionResponse;
import com.pseudoclient.onboarding.dto.DecisionOutcomeResponse;
import com.pseudoclient.onboarding.dto.OwnershipDeclarationRequest;
import com.pseudoclient.onboarding.dto.RepresentativeRequest;
import com.pseudoclient.onboarding.dto.SeniorManagingOfficialRequest;
import com.pseudoclient.onboarding.dto.SessionResponse;
import com.pseudoclient.onboarding.events.ApplicationSubmittedEvent;
import com.pseudoclient.onboarding.exception.OnboardingException;
import com.pseudoclient.onboarding.repository.InMemorySubmittedApplicationStore;
import com.pseudoclient.onboarding.repository.InMemorySubmittedApplicationStore.SubmittedApplicationState;
import com.pseudoclient.onboarding.repository.SubmittedSnapshot;
import com.pseudoclient.onboarding.storage.FileStorageService;
import com.pseudoclient.onboarding.storage.StoredFile;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class OnboardingService {

    public static final String SUBMITTED_STATUS = "Submitted for compliance review";

    private static final Pattern LEI_PATTERN = Pattern.compile("^[A-Za-z0-9]{20}$");
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    private final InMemoryOnboardingSessionStore sessionStore;
    private final FileStorageService fileStorageService;
    private final InMemorySubmittedApplicationStore submittedApplicationStore;
    private final ApplicationReferenceGenerator referenceGenerator;
    private final ApplicationEventPublisher eventPublisher;

    public OnboardingService(InMemoryOnboardingSessionStore sessionStore,
                             FileStorageService fileStorageService,
                             InMemorySubmittedApplicationStore submittedApplicationStore,
                             ApplicationReferenceGenerator referenceGenerator,
                             ApplicationEventPublisher eventPublisher) {
        this.sessionStore = sessionStore;
        this.fileStorageService = fileStorageService;
        this.submittedApplicationStore = submittedApplicationStore;
        this.referenceGenerator = referenceGenerator;
        this.eventPublisher = eventPublisher;
    }

    public CreateSessionResponse createSession() {
        OnboardingSession session = sessionStore.create();
        session.setAuthenticatedOnEntry(true);
        return new CreateSessionResponse(session.getSessionId(), session.getCurrentStage(), session.getStatus());
    }

    public SessionResponse getSession(String sessionId) {
        return SessionResponse.from(requireSession(sessionId));
    }

    public void deleteSession(String sessionId) {
        fileStorageService.deleteSessionFiles(sessionId);
        sessionStore.remove(sessionId);
    }

    public SessionResponse updateStage1(String sessionId, CorporateEntityRequest request) {
        OnboardingSession session = getWritableSession(sessionId);
        validateCorporateRequest(request);
        session.setCorporateEntity(toCorporateEntity(request));
        session.setCurrentStage(Math.max(session.getCurrentStage(), 2));
        session.touch();
        return SessionResponse.from(session);
    }

    public SessionResponse updateStage2(String sessionId, RepresentativeRequest request) {
        OnboardingSession session = getWritableSession(sessionId);
        LocalDate dateOfBirth = parseRepresentativeDateOfBirth(request.dateOfBirth());
        session.setRepresentative(toRepresentative(request, dateOfBirth));
        session.setCurrentStage(Math.max(session.getCurrentStage(), 3));
        session.touch();
        return SessionResponse.from(session);
    }

    public SessionResponse updateOwnershipDeclaration(String sessionId, OwnershipDeclarationRequest request) {
        OnboardingSession session = getWritableSession(sessionId);
        session.setNoNaturalPersonHolds25Percent(request.noNaturalPersonHolds25Percent());
        if (request.noNaturalPersonHolds25Percent() && request.seniorManagingOfficial() != null) {
            SeniorManagingOfficialRequest smo = request.seniorManagingOfficial();
            session.setSeniorManagingOfficial(toSeniorManagingOfficial(smo, parseSeniorOfficialDateOfBirth(smo.dateOfBirth())));
        } else if (!request.noNaturalPersonHolds25Percent()) {
            session.setSeniorManagingOfficial(null);
        }
        session.touch();
        return SessionResponse.from(session);
    }

    public SessionResponse addBeneficialOwner(String sessionId, BeneficialOwnerRequest request) {
        OnboardingSession session = getWritableSession(sessionId);
        if (session.isNoNaturalPersonHolds25Percent()) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "Remove the alternative ownership declaration before adding beneficial owners.");
        }
        if (session.getBeneficialOwners().size() >= OnboardingSession.MAX_BENEFICIAL_OWNERS) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "A maximum of 10 beneficial owners can be declared.");
        }
        LocalDate dateOfBirth = parseBeneficialOwnerDateOfBirth(request.dateOfBirth());
        BeneficialOwner owner = toBeneficialOwner(request, dateOfBirth);
        BigDecimal combined = session.combinedOwnership().add(owner.getOwnershipPercentage());
        if (combined.compareTo(HUNDRED) > 0) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "Combined ownership across all beneficial owners must not exceed 100.00%.");
        }
        session.getBeneficialOwners().add(owner);
        session.touch();
        return SessionResponse.from(session);
    }

    public SessionResponse updateBeneficialOwner(String sessionId, String ownerId, BeneficialOwnerRequest request) {
        OnboardingSession session = getWritableSession(sessionId);
        BeneficialOwner existing = findOwner(session, ownerId);
        LocalDate dateOfBirth = parseBeneficialOwnerDateOfBirth(request.dateOfBirth());
        BeneficialOwner updated = toBeneficialOwner(request, dateOfBirth);
        BigDecimal combined = session.getBeneficialOwners().stream()
                .filter(owner -> !owner.getId().equals(existing.getId()))
                .map(BeneficialOwner::getOwnershipPercentage)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .add(updated.getOwnershipPercentage());
        if (combined.compareTo(HUNDRED) > 0) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "Combined ownership across all beneficial owners must not exceed 100.00%.");
        }
        updated.setId(existing.getId());
        int index = session.getBeneficialOwners().indexOf(existing);
        session.getBeneficialOwners().set(index, updated);
        session.touch();
        return SessionResponse.from(session);
    }

    public SessionResponse removeBeneficialOwner(String sessionId, String ownerId) {
        OnboardingSession session = getWritableSession(sessionId);
        BeneficialOwner existing = findOwner(session, ownerId);
        session.getBeneficialOwners().remove(existing);
        session.touch();
        return SessionResponse.from(session);
    }

    public SessionResponse completeStage3(String sessionId) {
        OnboardingSession session = getWritableSession(sessionId);
        validateStage3(session);
        session.setCurrentStage(Math.max(session.getCurrentStage(), 4));
        session.touch();
        return SessionResponse.from(session);
    }

    public SessionResponse updateStage4(String sessionId, BankingProfileRequest request) {
        OnboardingSession session = getWritableSession(sessionId);
        validateBankingRequest(request);
        BankingProfileConsent banking = new BankingProfileConsent();
        banking.setExpectedAnnualTurnover(request.expectedAnnualTurnover());
        banking.setPrimaryTransactionCountries(request.primaryTransactionCountries());
        banking.setSourceOfFunds(request.sourceOfFunds().trim());
        banking.setPrivacyNoticeAcknowledged(request.privacyNoticeAcknowledged());
        banking.setDataProcessingConsent(request.dataProcessingConsent());
        session.setBankingProfile(banking);
        session.setCurrentStage(Math.max(session.getCurrentStage(), 5));
        session.touch();
        return SessionResponse.from(session);
    }

    public SessionResponse uploadDocument(String sessionId, DocumentType documentType, MultipartFile file) {
        OnboardingSession session = getWritableSession(sessionId);
        StoredFile stored = fileStorageService.store(sessionId, documentType, file);
        UploadedDocument previous = session.getDocuments().get(documentType);
        if (previous != null) {
            fileStorageService.delete(sessionId, previous.getStoredFileName());
        }
        UploadedDocument document = new UploadedDocument();
        document.setType(documentType);
        document.setOriginalFileName(stored.originalFileName());
        document.setStoredFileName(stored.storedFileName());
        document.setContentType(stored.contentType());
        document.setSizeBytes(stored.sizeBytes());
        document.setUploadedAt(Instant.now());
        document.setVerified(true);
        session.getDocuments().put(documentType, document);
        session.touch();
        return SessionResponse.from(session);
    }

    public ConfirmationResponse submit(String sessionId) {
        OnboardingSession session = requireSession(sessionId);
        guardWritable(session);
        synchronized (session) {
            if (session.isSubmissionInProgress()) {
                throw new OnboardingException(HttpStatus.CONFLICT,
                        "Submission is already in progress. Wait for confirmation.");
            }
            session.setSubmissionInProgress(true);
        }
        try {
            validateForSubmission(session);
            String reference = referenceGenerator.next();
            Instant submittedAt = Instant.now();
            SubmittedSnapshot snapshot = SubmittedSnapshot.from(session, reference, submittedAt);
            try {
                submittedApplicationStore.commit(snapshot);
            } catch (RuntimeException ex) {
                throw new OnboardingException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "Submission failed due to a temporary system error. Retry submitting the application.");
            }

            session.setApplicationReference(reference);
            session.setSubmittedAt(submittedAt);
            session.setStatus(SessionStatus.SUBMITTED_FOR_COMPLIANCE_REVIEW);
            session.setCurrentStage(6);
            session.touch();
            ConfirmationResponse confirmation = buildConfirmation(session);
            eventPublisher.publishEvent(
                    ApplicationSubmittedEvent.of(reference, sessionId, SUBMITTED_STATUS, submittedAt));
            return confirmation;
        } finally {
            synchronized (session) {
                session.setSubmissionInProgress(false);
            }
        }
    }

    public DecisionOutcomeResponse getDecision(String sessionId) {
        OnboardingSession session = requireSession(sessionId);
        requireAuthenticatedEntry(session);
        Optional<SubmittedApplicationState> state = submittedApplicationStore.findBySessionId(sessionId);
        if (state.isPresent()) {
            Optional<InMemorySubmittedApplicationStore.FailureNotice> notice =
                    submittedApplicationStore.failureNotice(state.get().applicationReference());
            return DecisionOutcomeResponse.from(
                    state.get(),
                    notice.map(InMemorySubmittedApplicationStore.FailureNotice::uiMessage).orElse(null),
                    notice.map(InMemorySubmittedApplicationStore.FailureNotice::backendMessage).orElse(null));
        }
        if (!session.isSubmitted()) {
            throw new OnboardingException(HttpStatus.CONFLICT,
                    "Application has not been submitted for compliance review.");
        }
        throw new OnboardingException(HttpStatus.NOT_FOUND, "Submitted application snapshot not found.");
    }

    public void guardDecisionReadOnly(String sessionId) {
        OnboardingSession session = requireSession(sessionId);
        requireAuthenticatedEntry(session);
        Optional<SubmittedApplicationState> state = submittedApplicationStore.findBySessionId(sessionId);
        if (state.isPresent() && state.get().decisionRecord() != null) {
            throw new OnboardingException(HttpStatus.CONFLICT,
                    "Modification blocked on read-only "
                            + state.get().decisionRecord().decisionOutcome() + " decision record.");
        }
        guardWritable(session);
        throw new OnboardingException(HttpStatus.CONFLICT,
                "Application has not been submitted for compliance review.");
    }

    private void requireAuthenticatedEntry(OnboardingSession session) {
        if (!session.isAuthenticatedOnEntry()) {
            throw new OnboardingException(HttpStatus.UNAUTHORIZED,
                    "Unauthenticated access to onboarding portal rejected.");
        }
    }

    private OnboardingSession requireSession(String sessionId) {
        return sessionStore.find(sessionId)
                .orElseThrow(() -> new OnboardingException(HttpStatus.NOT_FOUND,
                        "Onboarding session not found or has expired."));
    }

    private OnboardingSession getWritableSession(String sessionId) {
        OnboardingSession session = requireSession(sessionId);
        guardWritable(session);
        return session;
    }

    private void guardWritable(OnboardingSession session) {
        if (session.isSubmitted()) {
            throw new OnboardingException(HttpStatus.CONFLICT,
                    "Submitted applications are read-only and cannot be modified.");
        }
        if (session.isSubmissionInProgress()) {
            throw new OnboardingException(HttpStatus.CONFLICT,
                    "Submission is already in progress. Wait for confirmation.");
        }
    }

    private BeneficialOwner findOwner(OnboardingSession session, String ownerId) {
        return session.getBeneficialOwners().stream()
                .filter(owner -> owner.getId().equals(ownerId))
                .findFirst()
                .orElseThrow(() -> new OnboardingException(HttpStatus.NOT_FOUND, "Beneficial owner not found."));
    }

    // ---- Validation & mapping -------------------------------------------------

    private void validateCorporateRequest(CorporateEntityRequest request) {
        validateCorporateFields(request.legalName(), request.legalForm(), request.countryOfIncorporation(),
                request.companyRegistrationNumber(), request.vatNumber(), request.registeredStreetAddress(),
                request.registeredPostalCode(), request.registeredCity(), request.registeredCountry(),
                request.naceCode(), request.lei());
    }

    private void validateCorporateFields(String legalName, String legalForm, String countryOfIncorporation,
                                         String companyRegistrationNumber, String vatNumber, String street,
                                         String postalCode, String city, String country, String naceCode, String lei) {
        String message = "Complete all mandatory corporate entity details before continuing.";
        ValidationSupport.requireText(legalName, message);
        ValidationSupport.requireText(legalForm, message);
        ValidationSupport.requireText(countryOfIncorporation, message);
        ValidationSupport.requireText(companyRegistrationNumber, message);
        ValidationSupport.requireText(vatNumber, message);
        ValidationSupport.requireText(street, message);
        ValidationSupport.requireText(postalCode, message);
        ValidationSupport.requireText(city, message);
        ValidationSupport.requireText(country, message);
        ValidationSupport.requireText(naceCode, message);
        validateLei(lei);
    }

    private void validateLei(String lei) {
        if (lei == null || lei.trim().isEmpty()) {
            return;
        }
        String trimmed = lei.trim();
        if (trimmed.length() != 20) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "Legal Entity Identifier must contain exactly 20 alphanumeric characters.");
        }
        if (!LEI_PATTERN.matcher(trimmed).matches()) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "Legal Entity Identifier must contain letters and digits only.");
        }
    }

    private CorporateEntity toCorporateEntity(CorporateEntityRequest request) {
        CorporateEntity entity = new CorporateEntity();
        entity.setLegalName(request.legalName().trim());
        entity.setTradingName(ValidationSupport.trimToNull(request.tradingName()));
        entity.setLegalForm(request.legalForm().trim());
        entity.setCountryOfIncorporation(request.countryOfIncorporation().trim());
        entity.setCompanyRegistrationNumber(request.companyRegistrationNumber().trim());
        entity.setLei(ValidationSupport.trimToNull(request.lei()));
        entity.setVatNumber(request.vatNumber().trim());
        entity.setRegisteredStreetAddress(request.registeredStreetAddress().trim());
        entity.setRegisteredPostalCode(request.registeredPostalCode().trim());
        entity.setRegisteredCity(request.registeredCity().trim());
        entity.setRegisteredCountry(request.registeredCountry().trim());
        entity.setNaceCode(request.naceCode().trim());
        return entity;
    }

    private LocalDate parseRepresentativeDateOfBirth(String value) {
        LocalDate dateOfBirth = ValidationSupport.parseDisplayDate(value,
                "Enter the date of birth in dd/MM/yyyy format.",
                "Enter a valid calendar date for the date of birth.");
        ValidationSupport.requireAdult(dateOfBirth, "The authorised representative must be at least 18 years old.");
        return dateOfBirth;
    }

    private AuthorisedRepresentative toRepresentative(RepresentativeRequest request, LocalDate dateOfBirth) {
        AuthorisedRepresentative representative = new AuthorisedRepresentative();
        representative.setFullLegalName(request.fullLegalName().trim());
        representative.setRoleOrTitle(request.roleOrTitle().trim());
        representative.setDateOfBirth(dateOfBirth);
        representative.setNationality(request.nationality().trim());
        representative.setStreetAddress(request.streetAddress().trim());
        representative.setPostalCode(request.postalCode().trim());
        representative.setCity(request.city().trim());
        representative.setCountry(request.country().trim());
        representative.setWorkEmail(request.workEmail().trim());
        representative.setTelephoneNumber(request.telephoneNumber().trim());
        return representative;
    }

    private LocalDate parseBeneficialOwnerDateOfBirth(String value) {
        LocalDate dateOfBirth = ValidationSupport.parseDisplayDate(value,
                "Enter the date of birth in dd/MM/yyyy format.",
                "Enter a valid calendar date for the date of birth.");
        ValidationSupport.requireAdult(dateOfBirth, "Each beneficial owner must be at least 18 years old.");
        return dateOfBirth;
    }

    private BeneficialOwner toBeneficialOwner(BeneficialOwnerRequest request, LocalDate dateOfBirth) {
        validateOwnershipPercentage(request.ownershipPercentage());
        BeneficialOwner owner = new BeneficialOwner();
        owner.setFullLegalName(request.fullLegalName().trim());
        owner.setDateOfBirth(dateOfBirth);
        owner.setNationality(request.nationality().trim());
        owner.setCountryOfResidence(request.countryOfResidence().trim());
        owner.setOwnershipPercentage(request.ownershipPercentage().setScale(2, RoundingMode.HALF_UP));
        owner.setPepDeclaration(request.pepDeclaration());
        return owner;
    }

    private void validateOwnershipPercentage(BigDecimal ownershipPercentage) {
        if (ownershipPercentage == null || ownershipPercentage.compareTo(OnboardingSession.MIN_OWNERSHIP) < 0) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "Each declared beneficial owner must hold at least 25.00% ownership or control.");
        }
        if (ownershipPercentage.compareTo(OnboardingSession.MAX_OWNERSHIP) > 0) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, "Ownership percentage must not exceed 100.00%.");
        }
    }

    private LocalDate parseSeniorOfficialDateOfBirth(String value) {
        LocalDate dateOfBirth = ValidationSupport.parseDisplayDate(value,
                "Enter the date of birth in dd/MM/yyyy format.",
                "Enter a valid calendar date for the date of birth.");
        ValidationSupport.requireAdult(dateOfBirth, "The senior managing official must be at least 18 years old.");
        return dateOfBirth;
    }

    private SeniorManagingOfficial toSeniorManagingOfficial(SeniorManagingOfficialRequest request, LocalDate dateOfBirth) {
        SeniorManagingOfficial official = new SeniorManagingOfficial();
        official.setFullLegalName(ValidationSupport.requireText(request.fullLegalName(),
                "Complete all mandatory senior managing official details before continuing."));
        official.setDateOfBirth(dateOfBirth);
        official.setNationality(ValidationSupport.requireText(request.nationality(),
                "Complete all mandatory senior managing official details before continuing."));
        official.setCountryOfResidence(ValidationSupport.requireText(request.countryOfResidence(),
                "Complete all mandatory senior managing official details before continuing."));
        official.setRoleOrPosition(ValidationSupport.requireText(request.roleOrPosition(),
                "Complete all mandatory senior managing official details before continuing."));
        official.setPepDeclaration(ValidationSupport.requireText(request.pepDeclaration(),
                "Select a PEP declaration."));
        return official;
    }

    private void validateStage3(OnboardingSession session) {
        if (session.isNoNaturalPersonHolds25Percent()) {
            SeniorManagingOfficial official = session.getSeniorManagingOfficial();
            String missing = "Complete all mandatory senior managing official details before continuing.";
            if (official == null) {
                throw new OnboardingException(HttpStatus.BAD_REQUEST, missing);
            }
            ValidationSupport.requireText(official.getFullLegalName(), missing);
            ValidationSupport.requireText(official.getNationality(), missing);
            ValidationSupport.requireText(official.getCountryOfResidence(), missing);
            ValidationSupport.requireText(official.getRoleOrPosition(), missing);
            ValidationSupport.requireText(official.getPepDeclaration(), "Select a PEP declaration.");
            if (official.getDateOfBirth() == null) {
                throw new OnboardingException(HttpStatus.BAD_REQUEST, "Enter the date of birth in dd/MM/yyyy format.");
            }
            ValidationSupport.requireAdult(official.getDateOfBirth(),
                    "The senior managing official must be at least 18 years old.");
            return;
        }
        List<BeneficialOwner> owners = session.getBeneficialOwners();
        if (owners.isEmpty()) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "Add at least one beneficial owner or declare that no natural person holds 25.00% or more ownership.");
        }
        if (owners.size() > OnboardingSession.MAX_BENEFICIAL_OWNERS) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "A maximum of 10 beneficial owners can be declared.");
        }
        BigDecimal combined = BigDecimal.ZERO;
        for (BeneficialOwner owner : owners) {
            validateOwnershipPercentage(owner.getOwnershipPercentage());
            combined = combined.add(owner.getOwnershipPercentage());
        }
        if (combined.compareTo(HUNDRED) > 0) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "Combined ownership across all beneficial owners must not exceed 100.00%.");
        }
    }

    private void validateBankingRequest(BankingProfileRequest request) {
        if (request.expectedAnnualTurnover() == null || request.expectedAnnualTurnover().compareTo(BigDecimal.ZERO) <= 0) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "Annual turnover must exceed 0.00 EUR.");
        }
        if (request.primaryTransactionCountries() == null || request.primaryTransactionCountries().isEmpty()) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, "Primary transaction country selection is empty.");
        }
        ValidationSupport.requireText(request.sourceOfFunds(), "Source of funds is required.");
        if (request.sourceOfFunds().trim().length() > 500) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, "Source of funds exceeded 500 characters.");
        }
        if (!request.privacyNoticeAcknowledged()) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "GDPR privacy notice acknowledgement missing.");
        }
        if (!request.dataProcessingConsent()) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "GDPR data processing consent missing.");
        }
    }

    private void validateForSubmission(OnboardingSession session) {
        CorporateEntity entity = session.getCorporateEntity();
        if (entity == null) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "Complete all mandatory corporate entity details before continuing.");
        }
        validateCorporateFields(entity.getLegalName(), entity.getLegalForm(), entity.getCountryOfIncorporation(),
                entity.getCompanyRegistrationNumber(), entity.getVatNumber(), entity.getRegisteredStreetAddress(),
                entity.getRegisteredPostalCode(), entity.getRegisteredCity(), entity.getRegisteredCountry(),
                entity.getNaceCode(), entity.getLei());

        AuthorisedRepresentative representative = session.getRepresentative();
        if (representative == null) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "Complete all mandatory authorised representative details before continuing.");
        }
        String repMissing = "Complete all mandatory authorised representative details before continuing.";
        ValidationSupport.requireText(representative.getFullLegalName(), repMissing);
        ValidationSupport.requireText(representative.getRoleOrTitle(), repMissing);
        ValidationSupport.requireText(representative.getNationality(), repMissing);
        ValidationSupport.requireText(representative.getStreetAddress(), repMissing);
        ValidationSupport.requireText(representative.getPostalCode(), repMissing);
        ValidationSupport.requireText(representative.getCity(), repMissing);
        ValidationSupport.requireText(representative.getCountry(), repMissing);
        ValidationSupport.requireText(representative.getWorkEmail(), "Enter a valid work email address.");
        ValidationSupport.requireText(representative.getTelephoneNumber(),
                "Enter the telephone number in international format starting with +.");
        if (representative.getDateOfBirth() == null) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, "Enter the date of birth in dd/MM/yyyy format.");
        }
        ValidationSupport.requireAdult(representative.getDateOfBirth(),
                "The authorised representative must be at least 18 years old.");

        validateStage3(session);

        BankingProfileConsent banking = session.getBankingProfile();
        if (banking == null) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, "Complete the banking profile and GDPR consent details.");
        }
        validateBankingRequest(new BankingProfileRequest(
                banking.getExpectedAnnualTurnover(),
                banking.getPrimaryTransactionCountries(),
                banking.getSourceOfFunds(),
                banking.isPrivacyNoticeAcknowledged(),
                banking.isDataProcessingConsent()));

        if (!session.getDocuments().containsKey(DocumentType.CERTIFICATE_OF_INCORPORATION)) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "Upload the Certificate of incorporation before submitting.");
        }
        if (!session.getDocuments().containsKey(DocumentType.IDENTITY_DOCUMENT)) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST,
                    "Upload an identity document for a beneficial owner or authorised signatory before submitting.");
        }
    }

    private ConfirmationResponse buildConfirmation(OnboardingSession session) {
        CorporateEntity entity = session.getCorporateEntity();
        AuthorisedRepresentative rep = session.getRepresentative();
        BankingProfileConsent banking = session.getBankingProfile();

        String submittedTimestamp = TIMESTAMP_FORMAT.format(
                LocalDateTime.ofInstant(session.getSubmittedAt(), ZoneId.systemDefault()));

        StringBuilder corporate = new StringBuilder();
        corporate.append(entity.getLegalName());
        if (entity.getTradingName() != null) {
            corporate.append(" (trading as ").append(entity.getTradingName()).append(")");
        }
        corporate.append(", ").append(entity.getLegalForm())
                .append(", ").append(entity.getCountryOfIncorporation())
                .append(", ").append(entity.getCompanyRegistrationNumber());

        String representativeSummary = rep.getFullLegalName() + ", " + rep.getRoleOrTitle() + ", " + rep.getWorkEmail();

        String beneficialSummary;
        if (session.isNoNaturalPersonHolds25Percent()) {
            SeniorManagingOfficial official = session.getSeniorManagingOfficial();
            beneficialSummary = "No natural person holds 25.00% or more ownership or control. "
                    + "Senior managing official: " + official.getFullLegalName() + ", "
                    + official.getRoleOrPosition() + ", PEP: " + official.getPepDeclaration() + ".";
        } else {
            long pepYes = session.getBeneficialOwners().stream()
                    .filter(owner -> "Yes".equals(owner.getPepDeclaration())).count();
            long pepNo = session.getBeneficialOwners().size() - pepYes;
            beneficialSummary = session.getBeneficialOwners().size() + " beneficial owner(s) declared; combined ownership "
                    + formatPercentage(session.combinedOwnership()) + "; PEP declarations: "
                    + pepYes + " Yes, " + pepNo + " No.";
        }

        String turnoverSummary = "EUR " + formatAmount(banking.getExpectedAnnualTurnover())
                + "; Primary transaction countries: " + String.join(", ", banking.getPrimaryTransactionCountries()) + ".";

        String gdprSummary = "Privacy notice acknowledged: " + yesNo(banking.isPrivacyNoticeAcknowledged())
                + ". Explicit data processing consent: " + yesNo(banking.isDataProcessingConsent()) + ".";

        long mandatoryUploaded = session.getDocuments().keySet().stream().filter(DocumentType::isMandatory).count();
        long mandatoryTotal = List.of(DocumentType.values()).stream().filter(DocumentType::isMandatory).count();
        List<String> fileNames = new ArrayList<>();
        for (DocumentType type : DocumentType.values()) {
            UploadedDocument document = session.getDocuments().get(type);
            if (document != null) {
                fileNames.add(document.getOriginalFileName());
            }
        }
        String documentsSummary = session.getDocuments().size() + " document(s) uploaded; mandatory documents verified: "
                + mandatoryUploaded + " of " + mandatoryTotal + "; verified files: " + String.join(", ", fileNames) + ".";

        return new ConfirmationResponse(
                session.getApplicationReference(),
                SUBMITTED_STATUS,
                submittedTimestamp,
                true,
                corporate.toString(),
                representativeSummary,
                beneficialSummary,
                turnoverSummary,
                gdprSummary,
                documentsSummary);
    }

    private String formatPercentage(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString() + "%";
    }

    private String formatAmount(BigDecimal value) {
        DecimalFormat format = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));
        return format.format(value);
    }

    private String yesNo(boolean value) {
        return value ? "Yes" : "No";
    }
}
