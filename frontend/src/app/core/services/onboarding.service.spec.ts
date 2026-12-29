import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { DecisionOutcomeResponse } from '../models/onboarding.models';
import { OnboardingService } from './onboarding.service';

describe('OnboardingService decision state', () => {
  let service: OnboardingService;
  let httpMock: HttpTestingController;

  const decisionResponse: DecisionOutcomeResponse = {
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
      evaluationDurationSeconds: '0.12',
      ruleOutcomes: [],
      recordLockStatus: 'Read-only',
    },
  };

  function createActiveSession(sessionId: string): void {
    service.createSession().subscribe();
    httpMock.expectOne('/api/onboarding/sessions').flush({
      sessionId,
      currentStage: 1,
      status: 'IN_PROGRESS',
    });
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(OnboardingService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('fetches decision for the active session and updates the decision signal', () => {
    createActiveSession('sess-1');
    expect(service.decision()).toBeNull();

    let received: DecisionOutcomeResponse | undefined;
    service.getDecision().subscribe((value) => (received = value));

    const req = httpMock.expectOne('/api/onboarding/sessions/sess-1/decision');
    expect(req.request.method).toBe('GET');
    req.flush(decisionResponse);

    expect(received).toEqual(decisionResponse);
    expect(service.decision()).toEqual(decisionResponse);
  });

  it('does not overwrite decision state with a response from a previous session', () => {
    createActiveSession('sess-old');

    service.getDecision().subscribe();
    createActiveSession('sess-new');

    httpMock.expectOne('/api/onboarding/sessions/sess-old/decision').flush(decisionResponse);
    expect(service.decision()).toBeNull();
  });

  it('clears decision state on createSession and clearLocalSession', () => {
    createActiveSession('sess-1');
    service.getDecision().subscribe();
    httpMock.expectOne('/api/onboarding/sessions/sess-1/decision').flush(decisionResponse);
    expect(service.decision()).not.toBeNull();

    createActiveSession('sess-2');
    expect(service.decision()).toBeNull();

    service.getDecision().subscribe();
    httpMock.expectOne('/api/onboarding/sessions/sess-2/decision').flush(decisionResponse);
    expect(service.decision()).not.toBeNull();

    service.clearLocalSession();
    expect(service.decision()).toBeNull();
    expect(service.sessionId()).toBeNull();
  });

  it('clears decision state when discarding a session', () => {
    createActiveSession('sess-1');
    service.getDecision().subscribe();
    httpMock.expectOne('/api/onboarding/sessions/sess-1/decision').flush(decisionResponse);
    expect(service.decision()).not.toBeNull();

    service.discardSession().subscribe();
    expect(service.decision()).toBeNull();

    const deleteReq = httpMock.expectOne('/api/onboarding/sessions/sess-1');
    expect(deleteReq.request.method).toBe('DELETE');
    deleteReq.flush(null);
    expect(service.sessionId()).toBeNull();
  });
});
