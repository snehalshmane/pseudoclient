import { TestBed } from '@angular/core/testing';
import { ConfirmationResponse, DecisionOutcomeResponse } from '../../../core/models/onboarding.models';
import { ConfirmationView } from './confirmation-view';

describe('ConfirmationView', () => {
  const confirmation: ConfirmationResponse = {
    applicationReference: 'PC-EU-2026-000148',
    applicationStatus: 'Submitted for compliance review',
    submittedTimestamp: '29/12/2026 15:10:00',
    readOnly: true,
    corporateEntitySummary: 'Nordic Freight Holdings B.V. (Netherlands)',
    authorisedRepresentativeSummary: 'Clara Lindholm, Managing Director',
    beneficialOwnershipSummary: 'Henrik Lindholm (60.00%)',
    expectedAnnualTurnoverSummary: 'EUR 12,500,000.00',
    gdprAcknowledgementsSummary: 'Privacy notice and data processing consent acknowledged',
    supportingDocumentsSummary: 'Certificate of incorporation (verified); Identity document (verified)',
  };

  const evaluatingResponse: DecisionOutcomeResponse = {
    applicationReference: 'PC-EU-2026-000148',
    applicationStatus: 'Submitted for compliance review',
    evaluationState: 'Evaluating',
    corporateCustomerIdentifier: null,
    decisionTimestamp: null,
    decision: null,
  };

  const activeResponse: DecisionOutcomeResponse = {
    applicationReference: 'PC-EU-2026-000148',
    applicationStatus: 'Active',
    evaluationState: 'Completed',
    corporateCustomerIdentifier: 'PC-CUST-2026-000148',
    decisionTimestamp: '29/12/2026 15:10:05',
    decision: {
      decisionRecordIdentifier: 'PC-DEC-2026-000148',
      applicationReference: 'PC-EU-2026-000148',
      decisionOutcome: 'Active',
      decisionMode: 'Fully automated',
      corporateCustomerIdentifier: 'PC-CUST-2026-000148',
      decisionTimestamp: '29/12/2026 15:10:05',
      evaluationDurationSeconds: '0.05',
      ruleOutcomes: [
        {
          ruleIdentifier: 'POL-01',
          ruleName: 'EU incorporation and domicile',
          policyThresholdOrReferenceList: 'EU member states list',
          ruleResult: 'Pass',
          failureReason: null,
        },
      ],
      recordLockStatus: 'Read-only',
    },
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [ConfirmationView] }).compileComponents();
  });

  function summaryValues(host: HTMLElement): string[] {
    return Array.from(host.querySelectorAll('.pc-summary-list dd')).map(
      (node) => node.textContent?.trim() ?? '',
    );
  }

  it('shows Submitted status and exact evaluation-started message while evaluation is pending', () => {
    const fixture = TestBed.createComponent(ConfirmationView);
    fixture.componentRef.setInput('confirmation', confirmation);
    fixture.componentRef.setInput('decision', evaluatingResponse);
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Submitted for compliance review');
    expect(text).toContain('Automated onboarding decision evaluation started.');
    expect(text).toContain('PC-EU-2026-000148');
    expect(text).toContain('Your corporate client onboarding application has been submitted for compliance review.');
    expect(text).not.toContain('Your corporate client account is Active.');
    expect((fixture.nativeElement as HTMLElement).querySelectorAll('input, select, textarea').length).toBe(0);
  });

  it('updates in place to Active with reference, customer ID, timestamp, and both exact messages without changing submitted fields', () => {
    const fixture = TestBed.createComponent(ConfirmationView);
    fixture.componentRef.setInput('confirmation', confirmation);
    fixture.componentRef.setInput('decision', evaluatingResponse);
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    const summaryBefore = summaryValues(host);
    const summaryLabelsBefore = Array.from(host.querySelectorAll('.pc-summary-list dt')).map((n) =>
      n.textContent?.trim(),
    );

    fixture.componentRef.setInput('decision', activeResponse);
    fixture.detectChanges();

    const text = host.textContent ?? '';
    expect(text).toContain('Active');
    expect(text).toContain('PC-EU-2026-000148');
    expect(text).toContain('PC-CUST-2026-000148');
    expect(text).toContain('29/12/2026 15:10:05');
    expect(text).toContain(
      'Your corporate client onboarding application has been approved and your account status is now Active.',
    );
    expect(text).toContain('Your corporate client account is Active.');
    expect(text).not.toContain('Automated onboarding decision evaluation started.');

    expect(summaryValues(host)).toEqual(summaryBefore);
    expect(Array.from(host.querySelectorAll('.pc-summary-list dt')).map((n) => n.textContent?.trim())).toEqual(
      summaryLabelsBefore,
    );
    expect(host.querySelectorAll('input, select, textarea').length).toBe(0);
    expect(host.querySelector('.pc-summary-list')?.textContent).toContain('Nordic Freight Holdings B.V.');
  });
});
