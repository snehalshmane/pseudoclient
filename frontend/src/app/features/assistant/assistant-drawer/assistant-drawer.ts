import { CommonModule } from '@angular/common';
import { Component, DestroyRef, effect, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subscription, interval, switchMap, takeWhile } from 'rxjs';
import {
  DocumentType,
  OnboardingSession,
} from '../../../core/models/onboarding.models';
import {
  OnboardingService,
  extractApiErrorMessage,
} from '../../../core/services/onboarding.service';

const BACKEND_TO_UI_MESSAGES: Record<string, string> = {
  'Assistant rejected unsupported file format.':
    'Upload files in PDF, JPEG, or PNG format only.',
  'Assistant rejected file exceeding 10 MB.':
    'Each uploaded file must not exceed 10 MB.',
  'Document extraction timed out after 300 seconds.':
    'Reading the document exceeded the 5-minute time limit. No fields were changed. Retry or enter details manually.',
  'Concurrent document extraction attempt blocked.':
    'Wait until the current document finishes reading before uploading another file.',
  'Assistant update blocked on submitted application.':
    'Submitted applications are read-only and cannot be updated by the assistant.',
  'Document extraction failed due to system error.':
    'Document reading failed due to a temporary system error. Retry the upload or enter details manually.',
  'Uploaded document type outside onboarding scope.':
    'Document type not recognised. Upload a Certificate of incorporation, Articles of association, or Identity document.',
  'No readable content extracted from document.':
    'The uploaded document cannot be read. Upload a clearer copy or enter the details manually.',
};

@Component({
  selector: 'app-assistant-drawer',
  imports: [CommonModule],
  templateUrl: './assistant-drawer.html',
  styleUrl: './assistant-drawer.scss',
})
export class AssistantDrawer {
  private readonly onboarding = inject(OnboardingService);
  private readonly destroyRef = inject(DestroyRef);
  private pollSubscription: Subscription | null = null;

  readonly privacyAcknowledged = signal(false);
  readonly extractionConsent = signal(false);
  readonly error = signal<string | null>(null);
  readonly consentPromptOpen = signal(false);
  readonly consentConfirmationSuccess = signal(false);
  readonly uploadInProgress = signal(false);
  readonly session = this.onboarding.session;

  constructor() {
    this.destroyRef.onDestroy(() => this.pollSubscription?.unsubscribe());
    effect(() => {
      const session = this.session();
      if (session) {
        this.privacyAcknowledged.set(session.assistantPrivacyAcknowledged);
        this.extractionConsent.set(session.assistantExtractionConsent);
      }
    });
  }

  get state(): 'Open' | 'Minimised' | 'Closed' {
    return this.session()?.assistantInterfaceState ?? 'Closed';
  }

  get consentRecorded(): boolean {
    return (this.session()?.assistantPrivacyAcknowledged ?? false)
      && (this.session()?.assistantExtractionConsent ?? false);
  }

  get uploadDisabled(): boolean {
    const session = this.session();
    return this.uploadInProgress()
      || (session?.extractionProgressStatus ?? '') === 'Reading document'
      || (session?.readOnly ?? false);
  }

  open(): void {
    this.error.set(null);
    this.onboarding.updateAssistantInterfaceState('Open').subscribe({
      next: (session) => this.onboarding.updateSession(session),
      error: (err) => {
        const status = (err as { status?: number }).status;
        this.error.set(
          status === 401 || status === 403
            ? 'Authentication is required before using the onboarding assistant.'
            : extractApiErrorMessage(err, 'Unable to open the onboarding assistant.'),
        );
      },
    });
  }

  minimise(): void {
    this.onboarding.updateAssistantInterfaceState('Minimised').subscribe({
      next: (session) => this.onboarding.updateSession(session),
      error: (err) => this.error.set(extractApiErrorMessage(err, 'Unable to minimise the onboarding assistant.')),
    });
  }

  close(): void {
    this.onboarding.updateAssistantInterfaceState('Closed').subscribe({
      next: (session) => this.onboarding.updateSession(session),
      error: (err) => this.error.set(extractApiErrorMessage(err, 'Unable to close the onboarding assistant.')),
    });
  }

  initiateUpload(): void {
    this.error.set(null);
    if (!this.consentRecorded) {
      this.consentPromptOpen.set(true);
      this.privacyAcknowledged.set(false);
      this.extractionConsent.set(false);
      this.consentConfirmationSuccess.set(false);
      return;
    }
    if (this.uploadDisabled) {
      return;
    }
    this.openFilePicker();
  }

  openFilePicker(): void {
    if (this.uploadDisabled) {
      return;
    }
    document.querySelector<HTMLInputElement>('#assistant-file-picker')?.click();
  }

  confirmConsent(): void {
    this.error.set(null);
    if (!this.privacyAcknowledged()) {
      this.error.set('Acknowledge the privacy notice before enabling automated document extraction.');
      return;
    }
    if (!this.extractionConsent()) {
      this.error.set('Provide explicit consent for automated document extraction before uploading.');
      return;
    }
    this.onboarding
      .updateAssistantConsent(this.privacyAcknowledged(), this.extractionConsent())
      .subscribe({
        next: (session) => {
          this.onboarding.updateSession(session);
          this.consentPromptOpen.set(false);
          this.consentConfirmationSuccess.set(true);
          this.error.set(null);
        },
        error: (err) => {
          const apiMessage = extractApiErrorMessage(err, 'Unable to record assistant consent.');
          if (apiMessage === 'In-assistant privacy notice acknowledgement missing.') {
            this.error.set('Acknowledge the privacy notice before enabling automated document extraction.');
            return;
          }
          if (apiMessage === 'Automated document extraction consent missing.') {
            this.error.set('Provide explicit consent for automated document extraction before uploading.');
            return;
          }
          this.error.set(apiMessage);
        },
      });
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file || this.uploadDisabled) {
      return;
    }
    this.pollSubscription?.unsubscribe();
    this.pollSubscription = null;
    this.error.set(null);
    this.uploadInProgress.set(true);
    this.onboarding.uploadAssistantDocument(file).subscribe({
      next: (session) => {
        this.onboarding.updateSession(session);
        this.applyExtractionState(session);
        if (session.extractionProgressStatus === 'Reading document' && session.activeUploadId) {
          this.startPolling(session.activeUploadId);
        }
      },
      error: (err) => {
        this.uploadInProgress.set(false);
        this.error.set(this.mapMessage(extractApiErrorMessage(err, 'Unable to upload the document. Please retry.')));
      },
    });
  }

  formatSize(bytes: number): string {
    if (bytes < 1024) {
      return `${bytes} bytes`;
    }
    return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
  }

  assistantDocumentEntries(): {
    type: DocumentType | null;
    name: string;
    size: number;
    detectedType: string;
    carryOverStatus: string;
  }[] {
    const session = this.session();
    if (!session) {
      return [];
    }
    if (session.assistantUploads?.length) {
      return session.assistantUploads.map((document) => ({
        type: document.type,
        name: document.originalFileName,
        size: document.sizeBytes,
        detectedType: document.detectedDocumentType ?? 'Pending identification',
        carryOverStatus: document.stageFiveCarryOverStatus ?? 'Not carried forward',
      }));
    }
    return Object.entries(session.assistantDocuments).map(([type, document]) => ({
      type: type as DocumentType,
      name: document.originalFileName,
      size: document.sizeBytes,
      detectedType: document.detectedDocumentType ?? 'Selected document type',
      carryOverStatus: document.stageFiveCarryOverStatus ?? 'Not carried forward',
    }));
  }

  private startPolling(uploadId: string): void {
    this.pollSubscription = interval(150)
      .pipe(
        switchMap(() => this.onboarding.pollAssistantUpload(uploadId)),
        takeWhile((session) => session.extractionProgressStatus === 'Reading document', true),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (session) => {
          this.onboarding.updateSession(session);
          this.applyExtractionState(session);
        },
        error: (err) => {
          this.uploadInProgress.set(false);
          this.error.set(
            this.mapMessage(extractApiErrorMessage(err, 'Unable to read the document. Please retry.')),
          );
        },
      });
  }

  private applyExtractionState(session: OnboardingSession): void {
    if (session.extractionProgressStatus === 'Reading document') {
      this.error.set(null);
      return;
    }
    this.uploadInProgress.set(false);
    this.error.set(
      session.extractionErrorMessage
        ? this.mapMessage(session.extractionErrorMessage)
        : null,
    );
  }

  private mapMessage(backendMessage: string): string {
    return BACKEND_TO_UI_MESSAGES[backendMessage] ?? backendMessage;
  }
}
