package com.pseudoclient.onboarding.controller;

import com.pseudoclient.onboarding.domain.DocumentType;
import com.pseudoclient.onboarding.dto.BankingProfileRequest;
import com.pseudoclient.onboarding.dto.BeneficialOwnerRequest;
import com.pseudoclient.onboarding.dto.ConfirmationResponse;
import com.pseudoclient.onboarding.dto.CorporateEntityRequest;
import com.pseudoclient.onboarding.dto.CreateSessionResponse;
import com.pseudoclient.onboarding.dto.DecisionOutcomeResponse;
import com.pseudoclient.onboarding.dto.OwnershipDeclarationRequest;
import com.pseudoclient.onboarding.dto.RepresentativeRequest;
import com.pseudoclient.onboarding.dto.SessionResponse;
import com.pseudoclient.onboarding.service.OnboardingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/onboarding")
public class OnboardingController {

    private final OnboardingService onboardingService;

    public OnboardingController(OnboardingService onboardingService) {
        this.onboardingService = onboardingService;
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public CreateSessionResponse createSession() {
        return onboardingService.createSession();
    }

    @GetMapping("/sessions/{sessionId}")
    public SessionResponse getSession(@PathVariable String sessionId) {
        return onboardingService.getSession(sessionId);
    }

    @DeleteMapping("/sessions/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void discardSession(@PathVariable String sessionId) {
        onboardingService.deleteSession(sessionId);
    }

    @PutMapping("/sessions/{sessionId}/stage1")
    public SessionResponse updateStage1(@PathVariable String sessionId,
                                        @Valid @RequestBody CorporateEntityRequest request) {
        return onboardingService.updateStage1(sessionId, request);
    }

    @PutMapping("/sessions/{sessionId}/stage2")
    public SessionResponse updateStage2(@PathVariable String sessionId,
                                        @Valid @RequestBody RepresentativeRequest request) {
        return onboardingService.updateStage2(sessionId, request);
    }

    @PutMapping("/sessions/{sessionId}/stage3/declaration")
    public SessionResponse updateOwnershipDeclaration(@PathVariable String sessionId,
                                                      @RequestBody OwnershipDeclarationRequest request) {
        return onboardingService.updateOwnershipDeclaration(sessionId, request);
    }

    @PostMapping("/sessions/{sessionId}/stage3/beneficial-owners")
    @ResponseStatus(HttpStatus.CREATED)
    public SessionResponse addBeneficialOwner(@PathVariable String sessionId,
                                              @Valid @RequestBody BeneficialOwnerRequest request) {
        return onboardingService.addBeneficialOwner(sessionId, request);
    }

    @PutMapping("/sessions/{sessionId}/stage3/beneficial-owners/{ownerId}")
    public SessionResponse updateBeneficialOwner(@PathVariable String sessionId,
                                                 @PathVariable String ownerId,
                                                 @Valid @RequestBody BeneficialOwnerRequest request) {
        return onboardingService.updateBeneficialOwner(sessionId, ownerId, request);
    }

    @DeleteMapping("/sessions/{sessionId}/stage3/beneficial-owners/{ownerId}")
    public SessionResponse removeBeneficialOwner(@PathVariable String sessionId,
                                                 @PathVariable String ownerId) {
        return onboardingService.removeBeneficialOwner(sessionId, ownerId);
    }

    @PostMapping("/sessions/{sessionId}/stage3/complete")
    public SessionResponse completeStage3(@PathVariable String sessionId) {
        return onboardingService.completeStage3(sessionId);
    }

    @PutMapping("/sessions/{sessionId}/stage4")
    public SessionResponse updateStage4(@PathVariable String sessionId,
                                        @Valid @RequestBody BankingProfileRequest request) {
        return onboardingService.updateStage4(sessionId, request);
    }

    @PostMapping(path = "/sessions/{sessionId}/documents/{documentType}",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public SessionResponse uploadDocument(@PathVariable String sessionId,
                                          @PathVariable DocumentType documentType,
                                          @RequestParam("file") MultipartFile file) {
        return onboardingService.uploadDocument(sessionId, documentType, file);
    }

    @PostMapping("/sessions/{sessionId}/submit")
    public ResponseEntity<ConfirmationResponse> submit(@PathVariable String sessionId) {
        return ResponseEntity.ok(onboardingService.submit(sessionId));
    }

    @GetMapping("/sessions/{sessionId}/decision")
    public DecisionOutcomeResponse getDecision(@PathVariable String sessionId) {
        return onboardingService.getDecision(sessionId);
    }

    @PutMapping("/sessions/{sessionId}/decision")
    public DecisionOutcomeResponse updateDecisionViaPut(@PathVariable String sessionId,
                                                        @RequestBody(required = false) java.util.Map<String, Object> body) {
        onboardingService.guardDecisionReadOnly(sessionId);
        return onboardingService.getDecision(sessionId);
    }

    @PatchMapping("/sessions/{sessionId}/decision")
    public DecisionOutcomeResponse updateDecisionViaPatch(@PathVariable String sessionId,
                                                          @RequestBody(required = false) java.util.Map<String, Object> body) {
        onboardingService.guardDecisionReadOnly(sessionId);
        return onboardingService.getDecision(sessionId);
    }

    @DeleteMapping("/sessions/{sessionId}/decision")
    public DecisionOutcomeResponse deleteDecision(@PathVariable String sessionId) {
        onboardingService.guardDecisionReadOnly(sessionId);
        return onboardingService.getDecision(sessionId);
    }
}
