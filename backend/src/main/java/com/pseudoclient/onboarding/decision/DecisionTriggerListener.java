package com.pseudoclient.onboarding.decision;

import com.pseudoclient.onboarding.events.ApplicationSubmittedEvent;
import com.pseudoclient.onboarding.repository.InMemorySubmittedApplicationStore;
import com.pseudoclient.onboarding.repository.InMemorySubmittedApplicationStore.SubmittedApplicationState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class DecisionTriggerListener {

    private static final Logger log = LoggerFactory.getLogger(DecisionTriggerListener.class);

    private final InMemorySubmittedApplicationStore submittedStore;
    private final DecisionEvaluationService evaluationService;

    public DecisionTriggerListener(InMemorySubmittedApplicationStore submittedStore,
                                   DecisionEvaluationService evaluationService) {
        this.submittedStore = submittedStore;
        this.evaluationService = evaluationService;
    }

    @Async("decisionExecutor")
    @EventListener
    public void onApplicationSubmitted(ApplicationSubmittedEvent event) {
        try {
            if (event == null || !ApplicationSubmittedEvent.REQUIRED_INCOMING_STATUS.equals(event.incomingStatus())) {
                return;
            }
            Optional<SubmittedApplicationState> state =
                    submittedStore.findByApplicationReference(event.applicationReference());
            if (state.isEmpty()
                    || !InMemorySubmittedApplicationStore.SUBMITTED_STATUS.equals(state.get().status())
                    || state.get().decisionRecord() != null) {
                return;
            }
            evaluationService.evaluate(event);
        } catch (Exception ex) {
            log.error("Onboarding decision evaluation failed due to system error. {}", ex.getMessage());
        }
    }
}
