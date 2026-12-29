import { Component, computed, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { ConfirmationResponse, DecisionOutcomeResponse, DecisionRecord } from '../../../core/models/onboarding.models';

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

  readonly activeDecision = computed<DecisionRecord | null>(() => {
    const response = this.decision();
    const record = response?.decision ?? null;
    return record && record.decisionOutcome === 'Active' ? record : null;
  });

  readonly displayedStatus = computed<string>(() => {
    if (this.activeDecision()) {
      return this.decision()?.applicationStatus || 'Active';
    }
    return this.decision()?.applicationStatus || this.confirmation().applicationStatus;
  });
}
