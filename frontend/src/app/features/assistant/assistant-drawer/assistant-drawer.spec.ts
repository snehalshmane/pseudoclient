import { signal, WritableSignal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { OnboardingSession } from '../../../core/models/onboarding.models';
import { OnboardingService } from '../../../core/services/onboarding.service';
import { AssistantDrawer } from './assistant-drawer';

describe('AssistantDrawer', () => {
  let fixture: ComponentFixture<AssistantDrawer>;
  let sessionSignal: WritableSignal<OnboardingSession>;

  const blankSession = (): OnboardingSession => ({
    sessionId: 'session-1',
    currentStage: 2,
    status: 'IN_PROGRESS',
    readOnly: false,
    corporateEntity: null,
    representative: null,
    noNaturalPersonHolds25Percent: false,
    beneficialOwners: [],
    combinedOwnershipPercentage: 0,
    seniorManagingOfficial: null,
    bankingProfile: null,
    documents: {},
    applicationReference: null,
    submittedAt: null,
    assistantInterfaceState: 'Closed',
    assistantPrivacyAcknowledged: false,
    assistantExtractionConsent: false,
    assistantConsentGranted: false,
    conversationHistory: [],
    assistantDocuments: {},
    extractionProgressStatus: 'Consent required',
    pendingOverwriteRequests: [],
    skippedFields: [],
    assistantFilledFields: [],
  });

  beforeEach(async () => {
    sessionSignal = signal(blankSession());
    const mockService = {
      session: sessionSignal,
      updateSession: (session: OnboardingSession) => sessionSignal.set(session),
      updateAssistantInterfaceState: (state: 'Open' | 'Minimised' | 'Closed') => {
        const next = { ...sessionSignal(), assistantInterfaceState: state };
        sessionSignal.set(next);
        return of(next);
      },
      updateAssistantConsent: (privacy: boolean, extraction: boolean) => {
        const next = {
          ...sessionSignal(),
          assistantPrivacyAcknowledged: privacy,
          assistantExtractionConsent: extraction,
          assistantConsentGranted: privacy && extraction,
        };
        sessionSignal.set(next);
        return of(next);
      },
      uploadAssistantDocument: () => of(sessionSignal()),
    };

    await TestBed.configureTestingModule({
      imports: [AssistantDrawer],
      providers: [{ provide: OnboardingService, useValue: mockService }],
    }).compileComponents();
    fixture = TestBed.createComponent(AssistantDrawer);
  });

  it('opens, minimises, closes, and reopens without changing the stage', () => {
    fixture.detectChanges();
    const component = fixture.componentInstance;

    component.open();
    fixture.detectChanges();
    expect(component.state).toBe('Open');
    expect(sessionSignal().currentStage).toBe(2);

    component.minimise();
    fixture.detectChanges();
    expect(component.state).toBe('Minimised');

    component.open();
    fixture.detectChanges();
    expect(component.state).toBe('Open');

    component.close();
    fixture.detectChanges();
    expect(component.state).toBe('Closed');
  });

  it('blocks consent confirmation until both independent flags are selected', () => {
    const next = { ...sessionSignal(), assistantInterfaceState: 'Open' as const };
    sessionSignal.set(next);
    fixture.detectChanges();
    const component = fixture.componentInstance;

    component.confirmConsent();
    expect(component.error()).toBe(
      'Acknowledge the privacy notice before enabling automated document extraction.',
    );

    component.privacyAcknowledged.set(true);
    component.confirmConsent();
    expect(component.error()).toBe(
      'Provide explicit consent for automated document extraction before uploading.',
    );

    component.extractionConsent.set(true);
    component.confirmConsent();
    expect(sessionSignal().assistantConsentGranted).toBe(true);
  });
});
