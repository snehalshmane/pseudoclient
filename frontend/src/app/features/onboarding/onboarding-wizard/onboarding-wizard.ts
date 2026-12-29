import { CommonModule } from '@angular/common';
import { Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { EMPTY, Subscription, catchError, switchMap, takeWhile, timer } from 'rxjs';
import {
  ConfirmationResponse,
  DecisionOutcomeResponse,
  OnboardingSession,
  ReferenceData,
  StageStep,
} from '../../../core/models/onboarding.models';
import { OnboardingService } from '../../../core/services/onboarding.service';
import { ReferenceDataService } from '../../../core/services/reference-data.service';
import { Stage1Entity } from '../stage1-entity/stage1-entity';
import { Stage2Representative } from '../stage2-representative/stage2-representative';
import { Stage3BeneficialOwners } from '../stage3-beneficial-owners/stage3-beneficial-owners';
import { Stage4BankingConsent } from '../stage4-banking-consent/stage4-banking-consent';
import { Stage5Documents } from '../stage5-documents/stage5-documents';
import { ConfirmationView } from '../confirmation-view/confirmation-view';

interface StageSavedEvent {
  session: OnboardingSession;
  nextStep: number;
}

@Component({
  selector: 'app-onboarding-wizard',
  imports: [
    CommonModule,
    Stage1Entity,
    Stage2Representative,
    Stage3BeneficialOwners,
    Stage4BankingConsent,
    Stage5Documents,
    ConfirmationView,
  ],
  templateUrl: './onboarding-wizard.html',
  styleUrl: './onboarding-wizard.scss',
})
export class OnboardingWizard implements OnInit, OnDestroy {
  private static readonly DECISION_POLL_INTERVAL_MS = 1000;

  private readonly onboarding = inject(OnboardingService);
  private readonly referenceDataService = inject(ReferenceDataService);
  private decisionPollSubscription: Subscription | null = null;

  readonly userEmail = 'm.weber@nordicfreight.example';

  readonly steps: StageStep[] = [
    { number: 1, title: 'Corporate entity details' },
    { number: 2, title: 'Authorised representative' },
    { number: 3, title: 'Beneficial owners' },
    { number: 4, title: 'Banking profile and consent' },
    { number: 5, title: 'Supporting documents' },
  ];

  readonly step = signal(1);
  readonly session = signal<OnboardingSession | null>(null);
  readonly referenceData = signal<ReferenceData | null>(null);
  readonly confirmation = signal<ConfirmationResponse | null>(null);
  readonly decision = this.onboarding.decision;
  readonly loading = signal(true);
  readonly loadError = signal<string | null>(null);
  readonly signedOut = signal(false);
  readonly signingOut = signal(false);
  readonly signOutError = signal<string | null>(null);

  ngOnInit(): void {
    this.referenceDataService.getReferenceData().subscribe({
      next: (data) => this.referenceData.set(data),
      error: () =>
        this.loadError.set(
          'Unable to load reference data. Check that the onboarding backend is running and retry.',
        ),
    });
    this.startNewSession();
  }

  ngOnDestroy(): void {
    this.stopDecisionPolling();
  }

  startNewSession(): void {
    this.stopDecisionPolling();
    this.loading.set(true);
    this.loadError.set(null);
    this.confirmation.set(null);
    this.step.set(1);
    this.onboarding
      .createSession()
      .pipe(switchMap(() => this.onboarding.getSession()))
      .subscribe({
        next: (session) => {
          this.session.set(session);
          this.onboarding.updateSession(session);
          this.loading.set(false);
        },
        error: () => {
          this.loadError.set(
            'Unable to start a new onboarding session. Check that the onboarding backend is running and retry.',
          );
          this.loading.set(false);
        },
      });
  }

  onSaved(event: StageSavedEvent): void {
    this.session.set(event.session);
    this.onboarding.updateSession(event.session);
    this.step.set(event.nextStep);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  goBack(): void {
    if (this.step() > 1) {
      this.step.update((value) => value - 1);
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }
  }

  onConfirmed(confirmation: ConfirmationResponse): void {
    this.confirmation.set(confirmation);
    this.step.set(6);
    this.startDecisionPolling();
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  startNewApplication(): void {
    this.startNewSession();
  }

  isCompleted(stepNumber: number): boolean {
    return this.confirmation() !== null || this.step() > stepNumber;
  }

  signOut(): void {
    this.stopDecisionPolling();
    this.signingOut.set(true);
    this.signOutError.set(null);
    const finish = () => {
      this.signingOut.set(false);
      this.onboarding.clearLocalSession();
      this.session.set(null);
      this.confirmation.set(null);
      this.signedOut.set(true);
      this.step.set(1);
    };
    this.onboarding.discardSession().subscribe({
      next: finish,
      error: () => {
        this.signingOut.set(false);
        this.signOutError.set('Unable to sign out. Please retry.');
      },
    });
  }

  signIn(): void {
    this.signedOut.set(false);
    this.startNewSession();
  }

  private startDecisionPolling(): void {
    this.stopDecisionPolling();
    this.decisionPollSubscription = timer(0, OnboardingWizard.DECISION_POLL_INTERVAL_MS)
      .pipe(
        switchMap(() =>
          this.onboarding.getDecision().pipe(
            catchError(() => EMPTY),
          ),
        ),
        takeWhile(
          (response: DecisionOutcomeResponse) =>
            !response.decision && response.evaluationState !== 'Failed',
          true,
        ),
      )
      .subscribe();
  }

  private stopDecisionPolling(): void {
    if (this.decisionPollSubscription) {
      this.decisionPollSubscription.unsubscribe();
      this.decisionPollSubscription = null;
    }
  }
}
