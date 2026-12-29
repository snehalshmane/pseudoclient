import { HttpErrorResponse } from '@angular/common/http';
import { signal, WritableSignal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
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
    conversationHistory: [],
    assistantDocuments: {},
    assistantUploads: [],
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
    expect(sessionSignal().assistantPrivacyAcknowledged).toBe(true);
    expect(sessionSignal().assistantExtractionConsent).toBe(true);
  });

  it('opens consent only after Upload document and does not open the picker', () => {
    const next = { ...sessionSignal(), assistantInterfaceState: 'Open' as const };
    sessionSignal.set(next);
    fixture.detectChanges();
    const component = fixture.componentInstance;
    const picker = fixture.nativeElement.querySelector('#assistant-file-picker') as HTMLElement | null;
    const clickSpy = picker ? spyOn(picker, 'click') : null;

    component.initiateUpload();
    fixture.detectChanges();

    expect(component.consentPromptOpen()).toBe(true);
    expect(clickSpy?.calls.count() ?? 0).toBe(0);
    expect(fixture.nativeElement.textContent).toContain(
      'Review the privacy notice and confirm consent to automated document extraction before uploading.',
    );
    const confirmButton = fixture.nativeElement.querySelector('.assistant-confirm') as HTMLButtonElement;
    expect(confirmButton.disabled).toBeTrue();
  });

  it('records consent and enables a fresh upload without opening the picker automatically', () => {
    const next = { ...sessionSignal(), assistantInterfaceState: 'Open' as const };
    sessionSignal.set(next);
    fixture.detectChanges();
    const component = fixture.componentInstance;

    component.initiateUpload();
    component.privacyAcknowledged.set(true);
    component.extractionConsent.set(true);
    const picker = fixture.nativeElement.querySelector('#assistant-file-picker') as HTMLElement | null;
    const clickSpy = picker ? spyOn(picker, 'click') : null;
    component.confirmConsent();
    fixture.detectChanges();

    expect(sessionSignal().assistantPrivacyAcknowledged).toBe(true);
    expect(sessionSignal().assistantExtractionConsent).toBe(true);
    expect(component.consentPromptOpen()).toBe(false);
    expect(clickSpy?.calls.count() ?? 0).toBe(0);
    expect(fixture.nativeElement.textContent).toContain(
      'Consent recorded for automated document extraction during the current session.',
    );
  });

  it('maps backend consent failures and keeps the prompt open', () => {
    const next = { ...sessionSignal(), assistantInterfaceState: 'Open' as const };
    sessionSignal.set(next);
    fixture.detectChanges();
    const component = fixture.componentInstance;
    const service = TestBed.inject(OnboardingService);
    spyOn(service, 'updateAssistantConsent').and.returnValues(
      throwError(
        () =>
          new HttpErrorResponse({
            error: { message: 'In-assistant privacy notice acknowledgement missing.' },
            status: 400,
          }),
      ),
      throwError(
        () =>
          new HttpErrorResponse({
            error: { message: 'Automated document extraction consent missing.' },
            status: 400,
          }),
      ),
    );

    component.initiateUpload();
    component.privacyAcknowledged.set(true);
    component.extractionConsent.set(true);
    component.confirmConsent();
    expect(component.consentPromptOpen()).toBe(true);
    expect(component.error()).toBe(
      'Acknowledge the privacy notice before enabling automated document extraction.',
    );

    component.confirmConsent();
    expect(component.consentPromptOpen()).toBe(true);
    expect(component.error()).toBe(
      'Provide explicit consent for automated document extraction before uploading.',
    );
  });

  it('opens the picker directly for subsequent uploads after consent', () => {
    const next = {
      ...sessionSignal(),
      assistantInterfaceState: 'Open' as const,
      assistantPrivacyAcknowledged: true,
      assistantExtractionConsent: true,
    };
    sessionSignal.set(next);
    fixture.detectChanges();
    const component = fixture.componentInstance;
    const picker = fixture.nativeElement.querySelector('#assistant-file-picker') as HTMLElement | null;
    const clickSpy = picker ? spyOn(picker, 'click') : null;

    component.initiateUpload();

    expect(component.consentPromptOpen()).toBe(false);
    expect(clickSpy?.calls.count()).toBe(1);
    expect(fixture.nativeElement.querySelector('select')).toBeNull();
  });
});
