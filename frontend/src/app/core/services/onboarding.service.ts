import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import {
  AuthorisedRepresentative,
  BankingProfileConsent,
  BeneficialOwnerPayload,
  ConfirmationResponse,
  CorporateEntity,
  CreateSessionResponse,
  DecisionOutcomeResponse,
  DocumentType,
  OnboardingSession,
  SeniorManagingOfficial,
} from '../models/onboarding.models';

/**
 * Coordinates the onboarding API. The active onboarding session id lives only in
 * memory (a signal) — no draft is written to browser storage, so a reload or
 * sign-out discards the in-progress application as required by the specification.
 */
@Injectable({ providedIn: 'root' })
export class OnboardingService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/onboarding';
  private readonly sessionIdState = signal<string | null>(null);
  private readonly decisionState = signal<DecisionOutcomeResponse | null>(null);

  readonly sessionId = this.sessionIdState.asReadonly();
  readonly session = signal<OnboardingSession | null>(null);

  updateSession(session: OnboardingSession): void {
    this.session.set(session);
  }
  readonly decision = this.decisionState.asReadonly();

  createSession(): Observable<CreateSessionResponse> {
    this.decisionState.set(null);
    return this.http
      .post<CreateSessionResponse>(`${this.baseUrl}/sessions`, {})
      .pipe(tap((response) => this.sessionIdState.set(response.sessionId)));
  }

  getSession(sessionId = this.requireSessionId()): Observable<OnboardingSession> {
    return this.http
      .get<OnboardingSession>(`${this.baseUrl}/sessions/${sessionId}`)
      .pipe(tap((session) => this.session.set(session)));
  }

  discardSession(): Observable<void> {
    this.decisionState.set(null);
    const sessionId = this.sessionIdState();
    if (!sessionId) {
      return new Observable<void>((subscriber) => {
        subscriber.next();
        subscriber.complete();
      });
    }
    return this.http
      .delete<void>(`${this.baseUrl}/sessions/${sessionId}`)
      .pipe(tap(() => this.sessionIdState.set(null)));
  }

  clearLocalSession(): void {
    this.sessionIdState.set(null);
    this.session.set(null);
    this.decisionState.set(null);

  }

  getAssistantState(): Observable<OnboardingSession> {
    return this.http
      .get<OnboardingSession>(
        `${this.baseUrl.replace('/onboarding', '/assistant')}/sessions/${this.requireSessionId()}/state`,
      )
      .pipe(tap((session) => this.session.set(session)));
  }

  updateAssistantInterfaceState(
    assistantInterfaceState: 'Open' | 'Minimised' | 'Closed',
  ): Observable<OnboardingSession> {
    return this.http
      .put<OnboardingSession>(
        `${this.baseUrl.replace('/onboarding', '/assistant')}/sessions/${this.requireSessionId()}/interface-state`,
        { assistantInterfaceState },
      )
      .pipe(tap((session) => this.session.set(session)));
  }

  updateAssistantConsent(
    privacyNoticeAcknowledged: boolean,
    automatedExtractionConsent: boolean,
  ): Observable<OnboardingSession> {
    return this.http
      .put<OnboardingSession>(
        `${this.baseUrl.replace('/onboarding', '/assistant')}/sessions/${this.requireSessionId()}/consent`,
        { privacyNoticeAcknowledged, automatedExtractionConsent },
      )
      .pipe(tap((session) => this.session.set(session)));
  }

  uploadAssistantDocument(file: File): Observable<OnboardingSession> {
    const formData = new FormData();
    formData.append('file', file);
    return this.http
      .post<OnboardingSession>(
        `${this.baseUrl.replace('/onboarding', '/assistant')}/sessions/${this.requireSessionId()}/uploads`,
        formData,
      )
      .pipe(tap((session) => this.session.set(session)));
  }

  pollAssistantUpload(uploadId: string): Observable<OnboardingSession> {
    return this.http
      .get<OnboardingSession>(
        `${this.baseUrl.replace('/onboarding', '/assistant')}/sessions/${this.requireSessionId()}/uploads/${uploadId}`,
      )
      .pipe(tap((session) => this.session.set(session)));
  }

  saveStage1(payload: CorporateEntity): Observable<OnboardingSession> {
    return this.http.put<OnboardingSession>(
      `${this.baseUrl}/sessions/${this.requireSessionId()}/stage1`,
      payload,
    );
  }

  saveStage2(payload: AuthorisedRepresentative): Observable<OnboardingSession> {
    return this.http.put<OnboardingSession>(
      `${this.baseUrl}/sessions/${this.requireSessionId()}/stage2`,
      payload,
    );
  }

  saveOwnershipDeclaration(
    noNaturalPersonHolds25Percent: boolean,
    seniorManagingOfficial: SeniorManagingOfficial | null,
  ): Observable<OnboardingSession> {
    return this.http.put<OnboardingSession>(
      `${this.baseUrl}/sessions/${this.requireSessionId()}/stage3/declaration`,
      { noNaturalPersonHolds25Percent, seniorManagingOfficial },
    );
  }

  addBeneficialOwner(payload: BeneficialOwnerPayload): Observable<OnboardingSession> {
    return this.http.post<OnboardingSession>(
      `${this.baseUrl}/sessions/${this.requireSessionId()}/stage3/beneficial-owners`,
      payload,
    );
  }

  updateBeneficialOwner(
    ownerId: string,
    payload: BeneficialOwnerPayload,
  ): Observable<OnboardingSession> {
    return this.http.put<OnboardingSession>(
      `${this.baseUrl}/sessions/${this.requireSessionId()}/stage3/beneficial-owners/${ownerId}`,
      payload,
    );
  }

  removeBeneficialOwner(ownerId: string): Observable<OnboardingSession> {
    return this.http.delete<OnboardingSession>(
      `${this.baseUrl}/sessions/${this.requireSessionId()}/stage3/beneficial-owners/${ownerId}`,
    );
  }

  completeStage3(): Observable<OnboardingSession> {
    return this.http.post<OnboardingSession>(
      `${this.baseUrl}/sessions/${this.requireSessionId()}/stage3/complete`,
      {},
    );
  }

  saveStage4(payload: BankingProfileConsent): Observable<OnboardingSession> {
    return this.http.put<OnboardingSession>(
      `${this.baseUrl}/sessions/${this.requireSessionId()}/stage4`,
      payload,
    );
  }

  uploadDocument(documentType: DocumentType, file: File): Observable<OnboardingSession> {
    const formData = new FormData();
    formData.append('file', file);
    return this.http.post<OnboardingSession>(
      `${this.baseUrl}/sessions/${this.requireSessionId()}/documents/${documentType}`,
      formData,
    );
  }

  submit(): Observable<ConfirmationResponse> {
    return this.http.post<ConfirmationResponse>(
      `${this.baseUrl}/sessions/${this.requireSessionId()}/submit`,
      {},
    );
  }

  getDecision(sessionId = this.requireSessionId()): Observable<DecisionOutcomeResponse> {
    return this.http
      .get<DecisionOutcomeResponse>(`${this.baseUrl}/sessions/${sessionId}/decision`)
      .pipe(
        tap((response) => {
          if (sessionId === this.sessionIdState()) {
            this.decisionState.set(response);
          }
        }),
      );
  }

  private requireSessionId(): string {
    const sessionId = this.sessionIdState();
    if (!sessionId) {
      throw new Error('No active onboarding session.');
    }
    return sessionId;
  }
}

export function extractApiErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof HttpErrorResponse) {
    const body = error.error;
    if (body && typeof body === 'object' && typeof body.message === 'string') {
      return body.message;
    }
    if (error.status === 0) {
      return 'Unable to reach the onboarding service. Check that the backend is running and retry.';
    }
  }
  return fallback;
}
