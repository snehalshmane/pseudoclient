import { signal } from '@angular/core';
import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { Observable, Subject, of, tap, throwError } from 'rxjs';
import {
  ConfirmationResponse,
  DecisionOutcomeResponse,
  OnboardingSession,
  ReferenceData,
} from '../../../core/models/onboarding.models';
import { OnboardingService } from '../../../core/services/onboarding.service';
import { ReferenceDataService } from '../../../core/services/reference-data.service';
import { OnboardingWizard } from './onboarding-wizard';

describe('OnboardingWizard decision polling', () => {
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

  const session: OnboardingSession = {
    sessionId: 'sess-1',
    currentStage: 5,
    status: 'SUBMITTED_FOR_COMPLIANCE_REVIEW',
    readOnly: true,
    corporateEntity: null,
    representative: null,
    noNaturalPersonHolds25Percent: false,
    beneficialOwners: [],
    combinedOwnershipPercentage: 0,
    seniorManagingOfficial: null,
    bankingProfile: null,
    documents: {},
    applicationReference: confirmation.applicationReference,
    submittedAt: confirmation.submittedTimestamp,
    assistantInterfaceState: 'Closed',
    assistantPrivacyAcknowledged: false,
    assistantExtractionConsent: false,
    conversationHistory: [],
    assistantDocuments: {},
    assistantUploads: [],
    extractionProgressStatus: '',
    pendingOverwriteRequests: [],
    skippedFields: [],
    assistantFilledFields: [],
  };

  const referenceData: ReferenceData = {
    euMemberStates: [],
    legalForms: [],
    naceCodes: [],
    nationalities: [],
  };

  const pendingDecision: DecisionOutcomeResponse = {
    applicationReference: confirmation.applicationReference,
    applicationStatus: 'Submitted for compliance review',
    evaluationState: 'Evaluating',
    corporateCustomerIdentifier: null,
    decisionTimestamp: null,
    decision: null,
  };

  const activeDecision: DecisionOutcomeResponse = {
    applicationReference: confirmation.applicationReference,
    applicationStatus: 'Active',
    evaluationState: 'Completed',
    corporateCustomerIdentifier: 'PC-CUST-2026-000148',
    decisionTimestamp: '29/12/2026 15:10:05',
    decision: {
      decisionRecordIdentifier: 'PC-DEC-2026-000148',
      applicationReference: confirmation.applicationReference,
      decisionOutcome: 'Active',
      decisionMode: 'Fully automated',
      corporateCustomerIdentifier: 'PC-CUST-2026-000148',
      decisionTimestamp: '29/12/2026 15:10:05',
      evaluationDurationSeconds: '0.05',
      ruleOutcomes: [],
      recordLockStatus: 'Read-only',
    },
  };

  function setup(getDecisionImpl: () => Observable<DecisionOutcomeResponse>) {
    const decisionState = signal<DecisionOutcomeResponse | null>(null);
    const sessionIdState = signal<string | null>('sess-1');
    const getDecisionSpy = jasmine
      .createSpy('getDecision')
      .and.callFake(() => getDecisionImpl().pipe(tap((response) => decisionState.set(response))));
    const createSessionSpy = jasmine.createSpy('createSession').and.callFake(() =>
      of({ sessionId: 'sess-1', currentStage: 1, status: 'IN_PROGRESS' as const }),
    );
    const onboardingMock = {
      sessionId: sessionIdState.asReadonly(),
      decision: decisionState.asReadonly(),
      createSession: createSessionSpy,
      updateSession: jasmine.createSpy('updateSession'),
      getSession: jasmine.createSpy('getSession').and.returnValue(of(session)),
      getDecision: getDecisionSpy,
      discardSession: jasmine.createSpy('discardSession').and.returnValue(of(undefined)),
      clearLocalSession: jasmine
        .createSpy('clearLocalSession')
        .and.callFake(() => sessionIdState.set(null)),
    };

    TestBed.configureTestingModule({
      imports: [OnboardingWizard],
      providers: [
        { provide: OnboardingService, useValue: onboardingMock },
        { provide: ReferenceDataService, useValue: { getReferenceData: () => of(referenceData) } },
      ],
    });
    TestBed.overrideComponent(OnboardingWizard, {
      set: {
        template: `@if (confirmation(); as c) {
          <app-confirmation-view [confirmation]="c" [decision]="decision()" />
        }`,
      },
    });

    const fixture = TestBed.createComponent(OnboardingWizard);
    return { fixture, wizard: fixture.componentInstance, getDecisionSpy, createSessionSpy };
  }

  it('transitions from pending Submitted to Active in place and stops polling without reload or field edits', fakeAsync(() => {
    const responses = new Subject<DecisionOutcomeResponse>();
    const { fixture, wizard, getDecisionSpy, createSessionSpy } = setup(() => {
      return responses.asObservable();
    });

    fixture.detectChanges();
    wizard.onConfirmed(confirmation);
    tick(0);

    responses.next(pendingDecision);
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    let text = host.textContent ?? '';
    expect(text).toContain('Automated onboarding decision evaluation started.');
    expect(text).toContain('Submitted for compliance review');
    expect(text).not.toContain('Your corporate client account is Active.');
    const summaryBefore = Array.from(host.querySelectorAll('.pc-summary-list dd')).map(
      (n) => n.textContent?.trim(),
    );

    tick(1000);
    expect(getDecisionSpy.calls.count()).toBe(2);

    responses.next(activeDecision);
    fixture.detectChanges();

    text = host.textContent ?? '';
    expect(text).toContain('Active');
    expect(text).toContain('PC-EU-2026-000148');
    expect(text).toContain('PC-CUST-2026-000148');
    expect(text).toContain('29/12/2026 15:10:05');
    expect(text).toContain(
      'Your corporate client onboarding application has been approved and your account status is now Active.',
    );
    expect(text).toContain('Your corporate client account is Active.');
    expect(text).not.toContain('Automated onboarding decision evaluation started.');

    expect(Array.from(host.querySelectorAll('.pc-summary-list dd')).map((n) => n.textContent?.trim())).toEqual(
      summaryBefore,
    );
    expect(host.querySelectorAll('input, select, textarea').length).toBe(0);

    tick(5000);
    expect(getDecisionSpy.calls.count()).toBe(2);
    expect(createSessionSpy.calls.count()).toBe(1);
    fixture.destroy();
  }));

  it('transitions from pending Submitted to Rejected in place, hides started banner and stops polling without customer ID', fakeAsync(() => {
    const responses = new Subject<DecisionOutcomeResponse>();
    const rejectedDecision: DecisionOutcomeResponse = {
      applicationReference: confirmation.applicationReference,
      applicationStatus: 'Rejected',
      evaluationState: 'Completed',
      corporateCustomerIdentifier: null,
      decisionTimestamp: '29/12/2026 15:14:22',
      decision: {
        decisionRecordIdentifier: 'PC-DEC-2026-000149',
        applicationReference: confirmation.applicationReference,
        decisionOutcome: 'Rejected',
        decisionMode: 'Fully automated',
        corporateCustomerIdentifier: null,
        decisionTimestamp: '29/12/2026 15:14:22',
        evaluationDurationSeconds: '0.08',
        ruleOutcomes: ['POL-01', 'POL-02', 'POL-03', 'POL-04', 'POL-05', 'POL-06'].map((id) => ({
          ruleIdentifier: id,
          ruleName: `${id} rule`,
          policyThresholdOrReferenceList: 'Reference',
          ruleResult: id === 'POL-02' ? 'Fail' : 'Pass',
          failureReason: id === 'POL-02'
            ? 'Beneficial owner PEP declaration must be No: Henrik Lindholm (PEP declaration: Yes).'
            : null,
        })),
        recordLockStatus: 'Read-only',
      },
    };

    const { fixture, wizard, getDecisionSpy, createSessionSpy } = setup(() => responses.asObservable());
    fixture.detectChanges();
    wizard.onConfirmed(confirmation);
    tick(0);
    responses.next(pendingDecision);
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    const summaryBefore = Array.from(host.querySelectorAll('.pc-summary-list dd')).map(
      (n) => n.textContent?.trim(),
    );
    expect(host.textContent).toContain('Automated onboarding decision evaluation started.');

    tick(1000);
    responses.next(rejectedDecision);
    fixture.detectChanges();

    const text = host.textContent ?? '';
    expect(text).toContain('Rejected');
    expect(text).toContain('29/12/2026 15:14:22');
    expect(text).toContain('POL-02');
    expect(text).toContain('Beneficial owner PEP declaration must be No: Henrik Lindholm (PEP declaration: Yes).');
    expect(text).toContain(
      'Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules.',
    );
    expect(text).not.toContain('Automated onboarding decision evaluation started.');
    expect(text).not.toContain('PC-CUST');
    expect(text).not.toContain('Corporate customer identifier');
    expect(Array.from(host.querySelectorAll('.pc-summary-list dd')).map((n) => n.textContent?.trim())).toEqual(
      summaryBefore,
    );
    expect(host.querySelectorAll('input, select, textarea').length).toBe(0);

    tick(10000);
    expect(getDecisionSpy.calls.count()).toBe(2);
    expect(createSessionSpy.calls.count()).toBe(1);
    expect(wizard.decision()?.applicationStatus).toBe('Rejected');
    fixture.destroy();
  }));

  it('continues polling after transient decision fetch errors until Active arrives', fakeAsync(() => {
    let attempts = 0;
    const { fixture, wizard, getDecisionSpy } = setup(() => {
      attempts += 1;
      return attempts === 1
        ? throwError(() => new Error('temporary network failure'))
        : of(activeDecision);
    });

    fixture.detectChanges();
    wizard.onConfirmed(confirmation);
    tick(0);
    expect(getDecisionSpy.calls.count()).toBe(1);
    expect(wizard.decision()).toBeNull();

    tick(1000);
    expect(getDecisionSpy.calls.count()).toBe(2);
    expect(wizard.decision()?.decision?.decisionOutcome).toBe('Active');

    tick(5000);
    expect(getDecisionSpy.calls.count()).toBe(2);
    fixture.destroy();
  }));

  it('stops polling when the wizard is destroyed or starts a new application', fakeAsync(() => {
    const responses = new Subject<DecisionOutcomeResponse>();
    const { fixture, wizard, getDecisionSpy } = setup(() => responses.asObservable());

    fixture.detectChanges();
    wizard.onConfirmed(confirmation);
    tick(0);
    expect(getDecisionSpy.calls.count()).toBe(1);

    wizard.startNewApplication();
    tick(3000);
    expect(getDecisionSpy.calls.count()).toBe(1);
    expect(wizard.confirmation()).toBeNull();

    wizard.onConfirmed(confirmation);
    tick(0);
    expect(getDecisionSpy.calls.count()).toBe(2);

    fixture.destroy();
    tick(3000);
    expect(getDecisionSpy.calls.count()).toBe(2);
  }));

  it('stops polling after a terminal evaluation failure', fakeAsync(() => {
    const responses = new Subject<DecisionOutcomeResponse>();
    const { fixture, wizard, getDecisionSpy } = setup(() => responses.asObservable());

    fixture.detectChanges();
    wizard.onConfirmed(confirmation);
    tick(0);
    expect(getDecisionSpy.calls.count()).toBe(1);

    responses.next({
      applicationReference: confirmation.applicationReference,
      applicationStatus: 'Submitted for compliance review',
      evaluationState: 'Failed',
      corporateCustomerIdentifier: null,
      decisionTimestamp: null,
      decision: null,
      uiMessage:
        'Automated onboarding decision evaluation exceeded the 5-minute time limit. Application remains Submitted for compliance review.',
    });
    tick(3000);

    expect(getDecisionSpy.calls.count()).toBe(1);
    expect(wizard.decision()?.evaluationState).toBe('Failed');
    fixture.destroy();
  }));

  it('stops polling on sign out', fakeAsync(() => {
    const responses = new Subject<DecisionOutcomeResponse>();
    const { fixture, wizard, getDecisionSpy } = setup(() => responses.asObservable());

    fixture.detectChanges();
    wizard.onConfirmed(confirmation);
    tick(0);
    expect(getDecisionSpy.calls.count()).toBe(1);

    wizard.signOut();
    tick(3000);
    expect(getDecisionSpy.calls.count()).toBe(1);
    expect(wizard.signedOut()).toBeTrue();
    fixture.destroy();
  }));
});
