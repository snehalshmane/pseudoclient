package com.pseudoclient.onboarding.assistant;

import com.pseudoclient.onboarding.dto.AssistantConsentRequest;
import com.pseudoclient.onboarding.dto.AssistantInterfaceStateRequest;
import com.pseudoclient.onboarding.dto.SessionResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @GetMapping("/sessions/{sessionId}/state")
    public SessionResponse getState(@PathVariable String sessionId) {
        return assistantService.getState(sessionId);
    }

    @PutMapping("/sessions/{sessionId}/interface-state")
    public SessionResponse updateInterfaceState(@PathVariable String sessionId,
                                                @RequestBody AssistantInterfaceStateRequest request) {
        return assistantService.updateInterfaceState(sessionId, request);
    }

    @PutMapping("/sessions/{sessionId}/consent")
    public SessionResponse updateConsent(@PathVariable String sessionId,
                                         @RequestBody AssistantConsentRequest request) {
        return assistantService.updateConsent(sessionId, request);
    }

    @PostMapping("/sessions/{sessionId}/uploads")
    public SessionResponse uploadDocument(@PathVariable String sessionId,
                                          @RequestParam("file") MultipartFile file) {
        return assistantService.uploadDocument(sessionId, file);
    }

    @GetMapping("/sessions/{sessionId}/uploads/{uploadId}")
    public SessionResponse pollUpload(@PathVariable String sessionId,
                                      @PathVariable String uploadId) {
        return assistantService.pollUpload(sessionId, uploadId);
    }
}
