package com.pseudoclient.onboarding.decision;

import com.pseudoclient.onboarding.events.ApplicationSubmittedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class DecisionTriggerListener {

    private static final Logger log = LoggerFactory.getLogger(DecisionTriggerListener.class);

    private final DecisionEvaluationService evaluationService;

    public DecisionTriggerListener(DecisionEvaluationService evaluationService) {
        this.evaluationService = evaluationService;
    }

    @Async("decisionExecutor")
    @EventListener
    public void onApplicationSubmitted(ApplicationSubmittedEvent event) {
        try {
            evaluationService.evaluate(event);
        } catch (Exception ex) {
            log.error(DecisionMessages.SYSTEM_ERROR_BACKEND, ex);
        }
    }
}
