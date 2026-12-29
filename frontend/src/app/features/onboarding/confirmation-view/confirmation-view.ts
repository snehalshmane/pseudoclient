import { Component, computed, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import {
  ConfirmationResponse,
  DecisionOutcomeResponse,
  DecisionRecord,
  RuleOutcome,
} from '../../../core/models/onboarding.models';

const REJECTED_SINGLE_UI =
  'Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules.';
const REJECTED_MULTI_UI =
  'Your corporate client onboarding application has been rejected. Review the listed policy reasons.';

@Component({
  selector: 'app-confirmation-view',
  imports: [MatButtonModule, MatIconModule],
  templateUrl: './confirmation-view.html',
  styleUrl: './confirmation-view.scss',
})
export class ConfirmationView {
  readonly confirmation = input.required<ConfirmationResponse>();
  readonly decision = input<DecisionOutcomeResponse | null>(null);
  readonly startNew = output<void>();

  readonly decidedRecord = computed<DecisionRecord | null>(() => this.decision()?.decision ?? null);

  readonly activeDecision = computed<DecisionRecord | null>(() => {
    const record = this.decidedRecord();
    return record && record.decisionOutcome === 'Active' ? record : null;
  });

  readonly rejectedDecision = computed<DecisionRecord | null>(() => {
    const record = this.decidedRecord();
    return record && record.decisionOutcome === 'Rejected' ? record : null;
  });

  readonly failedRuleOutcomes = computed<RuleOutcome[]>(() => {
    const rejected = this.rejectedDecision();
    return rejected ? rejected.ruleOutcomes.filter((outcome) => outcome.ruleResult === 'Fail') : [];
  });

  readonly rejectionMessage = computed<string>(() =>
    this.failedRuleOutcomes().length > 1 ? REJECTED_MULTI_UI : REJECTED_SINGLE_UI,
  );

  readonly showEvaluationStarted = computed<boolean>(
    () => this.decision()?.evaluationState === 'Evaluating',
  );

  readonly failureMessage = computed<string | null>(() =>
    this.decision()?.evaluationState === 'Failed' ? this.decision()?.uiMessage ?? null : null,
  );

  readonly displayedStatus = computed<string>(() => {
    return this.decision()?.applicationStatus || this.confirmation().applicationStatus;
  });
}
