import { CommonModule } from '@angular/common';
import { Component, effect, inject, signal } from '@angular/core';
import {
  DocumentType,
  OnboardingSession,
} from '../../../core/models/onboarding.models';
import {
  OnboardingService,
  extractApiErrorMessage,
} from '../../../core/services/onboarding.service';

@Component({
  selector: 'app-assistant-drawer',
  imports: [CommonModule],
  templateUrl: './assistant-drawer.html',
  styleUrl: './assistant-drawer.scss',
})
export class AssistantDrawer {
  private readonly onboarding = inject(OnboardingService);

  readonly privacyAcknowledged = signal(false);
  readonly extractionConsent = signal(false);
  readonly error = signal<string | null>(null);
  readonly consentPromptOpen = signal(false);
  readonly consentConfirmationSuccess = signal(false);
  readonly session = this.onboarding.session;

  constructor() {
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
    this.openFilePicker();
  }

  openFilePicker(): void {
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
    if (!file) {
      return;
    }
    this.error.set(null);
    this.onboarding.uploadAssistantDocument(file).subscribe({
      next: (session) => this.onboarding.updateSession(session),
      error: (err) =>
        this.error.set(extractApiErrorMessage(err, 'Unable to upload the document. Please retry.')),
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
}
