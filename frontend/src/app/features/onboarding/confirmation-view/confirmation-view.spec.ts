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

  function rejectedResponse(failures: Record<string, string>): DecisionOutcomeResponse {
    const ids = ['POL-01', 'POL-02', 'POL-03', 'POL-04', 'POL-05', 'POL-06'];
    const failCount = Object.keys(failures).length;
    return {
      applicationReference: 'PC-EU-2026-000148',
      applicationStatus: 'Rejected',
      evaluationState: 'Completed',
      corporateCustomerIdentifier: null,
      decisionTimestamp: '29/12/2026 15:14:22',
      uiMessage: failCount > 1
        ? 'Your corporate client onboarding application has been rejected. Review the listed policy reasons.'
        : 'Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules.',
      decision: {
        decisionRecordIdentifier: 'PC-DEC-2026-000222',
        applicationReference: 'PC-EU-2026-000148',
        decisionOutcome: 'Rejected',
        decisionMode: 'Fully automated',
        corporateCustomerIdentifier: null,
        decisionTimestamp: '29/12/2026 15:14:22',
        evaluationDurationSeconds: '0.12',
        ruleOutcomes: ids.map((id) => ({
          ruleIdentifier: id,
          ruleName: `${id} policy rule`,
          policyThresholdOrReferenceList: 'Configured policy reference',
          ruleResult: failures[id] ? 'Fail' : 'Pass',
          failureReason: failures[id] ?? null,
        })),
        recordLockStatus: 'Read-only',
      },
    };
  }

  it('renders single-rule Rejected status, decision timestamp, failed reason and exact generic UI message without customer ID', () => {
    const fixture = TestBed.createComponent(ConfirmationView);
    fixture.componentRef.setInput('confirmation', confirmation);
    fixture.componentRef.setInput('decision', null);
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    const summaryBefore = summaryValues(host);
    const reason =
      'Expected annual turnover EUR 60,000,000.00 exceeds the maximum EUR 50,000,000.00 automated onboarding limit.';

    fixture.componentRef.setInput('decision', rejectedResponse({ 'POL-03': reason }));
    fixture.detectChanges();

    const text = host.textContent ?? '';
    expect(text).toContain('Rejected');
    expect(text).toContain('PC-EU-2026-000148');
    expect(text).toContain('29/12/2026 15:14:22');
    expect(text).toContain('POL-03');
    expect(text).toContain(reason);
    expect(text).toContain(
      'Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules.',
    );
    expect(text).not.toContain('Review the listed policy reasons.');
    expect(text).not.toContain('Corporate customer identifier');
    expect(text).not.toContain('PC-CUST');
    expect(text).not.toContain('Automated onboarding decision evaluation started.');
    expect(text).not.toContain('Your corporate client account is Active.');
    expect(host.querySelectorAll('.pc-rejection-list .pc-rejection-item').length).toBe(1);
    expect(summaryValues(host)).toEqual(summaryBefore);
    expect(host.querySelectorAll('input, select, textarea').length).toBe(0);
    const buttons = Array.from(host.querySelectorAll('button')).map((b) => b.textContent?.trim());
    expect(buttons).toEqual(['Start a new onboarding application']);
  });

  it('renders every failed rule identifier and plain-language reason with exact multi-failure UI message for AC-18', () => {
    const fixture = TestBed.createComponent(ConfirmationView);
    fixture.componentRef.setInput('confirmation', confirmation);
    fixture.componentRef.setInput('decision', rejectedResponse({
      'POL-01': "Country of incorporation 'Switzerland' is not in the configured EU member states list.",
      'POL-02': 'Beneficial owner PEP declaration must be No: Henrik Lindholm (PEP declaration: Yes).',
      'POL-03': 'Expected annual turnover EUR 75,000,000.00 exceeds the maximum EUR 50,000,000.00 automated onboarding limit.',
    }));
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    const text = host.textContent ?? '';
    expect(text).toContain('Rejected');
    expect(text).toContain('29/12/2026 15:14:22');
    expect(text).toContain(
      'Your corporate client onboarding application has been rejected. Review the listed policy reasons.',
    );
    expect(text).not.toContain(
      'Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules.',
    );
    expect(text).toContain('POL-01');
    expect(text).toContain("Country of incorporation 'Switzerland' is not in the configured EU member states list.");
    expect(text).toContain('POL-02');
    expect(text).toContain('Beneficial owner PEP declaration must be No: Henrik Lindholm (PEP declaration: Yes).');
    expect(text).toContain('POL-03');
    expect(text).toContain('75,000,000.00');
    expect(text).not.toContain('Corporate customer identifier');
    expect(text).not.toContain('PC-CUST');
    expect(host.querySelectorAll('.pc-rejection-list .pc-rejection-item').length).toBe(3);
    expect(host.querySelectorAll('input, select, textarea').length).toBe(0);
  });

  it('updates in place from pending Submitted to Rejected without page reload or submitted field edits', () => {
    const fixture = TestBed.createComponent(ConfirmationView);
    fixture.componentRef.setInput('confirmation', confirmation);
    fixture.componentRef.setInput('decision', evaluatingResponse);
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    const summaryBefore = summaryValues(host);
    expect(host.textContent).toContain('Automated onboarding decision evaluation started.');

    fixture.componentRef.setInput('decision', rejectedResponse({
      'POL-06': 'Missing or incomplete requirements: Data processing consent.',
    }));
    fixture.detectChanges();

    const text = host.textContent ?? '';
    expect(text).toContain('Rejected');
    expect(text).toContain('Missing or incomplete requirements: Data processing consent.');
    expect(text).not.toContain('Automated onboarding decision evaluation started.');
    expect(text).not.toContain('PC-CUST');
    expect(summaryValues(host)).toEqual(summaryBefore);
    expect(host.querySelectorAll('input, select, textarea').length).toBe(0);
  });

  it('renders every terminal failure and duplicate/already/read-only UI message exactly', () => {
    const messages = [
      'Automated onboarding decision evaluation exceeded the 5-minute time limit. Application remains Submitted for compliance review.',
      'Automated onboarding decision evaluation failed due to a temporary system error. Application remains Submitted for compliance review.',
      'Required bank policy reference lists are unavailable. Application remains Submitted for compliance review.',
      'Onboarding decision evaluation is already in progress for the application.',
      'The onboarding application has already been decided as Active.',
      'The onboarding application has already been decided as Rejected.',
      'Completed onboarding decision records are read-only and cannot be modified.',
    ];

    for (const message of messages) {
      const fixture = TestBed.createComponent(ConfirmationView);
      fixture.componentRef.setInput('confirmation', confirmation);
      fixture.componentRef.setInput('decision', {
        applicationReference: 'PC-EU-2026-000148',
        applicationStatus: 'Submitted for compliance review',
        evaluationState: 'Failed',
        corporateCustomerIdentifier: null,
        decisionTimestamp: null,
        decision: null,
        uiMessage: message,
      });
      fixture.detectChanges();

      expect((fixture.nativeElement as HTMLElement).textContent).toContain(message);
      expect((fixture.nativeElement as HTMLElement).querySelectorAll('input, select, textarea').length).toBe(0);
      fixture.destroy();
    }
  });
});
