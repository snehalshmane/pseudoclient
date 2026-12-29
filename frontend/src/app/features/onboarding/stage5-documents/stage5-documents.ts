import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import {
  ConfirmationResponse,
  DocumentType,
  OnboardingSession,
  UploadedDocument,
} from '../../../core/models/onboarding.models';
import { formatFileSize } from '../../../core/date-utils';
import { OnboardingService, extractApiErrorMessage } from '../../../core/services/onboarding.service';

interface DocumentSlot {
  type: DocumentType;
  title: string;
  description: string;
  mandatory: boolean;
}

const MAX_FILE_SIZE_BYTES = 10 * 1024 * 1024;
const ALLOWED_EXTENSIONS = ['pdf', 'jpg', 'jpeg', 'png'];

@Component({
  selector: 'app-stage5-documents',
  imports: [CommonModule, MatButtonModule],
  templateUrl: './stage5-documents.html',
  styleUrl: './stage5-documents.scss',
})
export class Stage5Documents implements OnInit {
  private readonly onboarding = inject(OnboardingService);

  readonly session = input.required<OnboardingSession>();

  readonly confirmed = output<ConfirmationResponse>();
  readonly back = output<void>();

  readonly documentSlots: DocumentSlot[] = [
    {
      type: 'CERTIFICATE_OF_INCORPORATION',
      title: 'Certificate of incorporation',
      description:
        'Official commercial registry extract confirming active legal status. Accepted: PDF, JPEG, or PNG (maximum 10 MB).',
      mandatory: true,
    },
    {
      type: 'ARTICLES_OF_ASSOCIATION',
      title: 'Articles of association',
      description:
        'Current constitutional document detailing governance and signatory powers. Accepted: PDF, JPEG, or PNG (maximum 10 MB).',
      mandatory: false,
    },
    {
      type: 'IDENTITY_DOCUMENT',
      title: 'Identity document for beneficial owner or authorised signatory',
      description:
        'Valid government-issued passport or EU national identity card. Accepted: PDF, JPEG, or PNG (maximum 10 MB).',
      mandatory: true,
    },
  ];

  readonly documents = signal<Partial<Record<DocumentType, UploadedDocument>>>({});
  readonly error = signal<string | null>(null);
  readonly message = signal<string | null>(null);
  readonly uploading = signal<DocumentType | null>(null);
  readonly submitting = signal(false);

  ngOnInit(): void {
    this.documents.set({ ...this.session().documents });
  }

  formatSize(bytes: number): string {
    return formatFileSize(bytes);
  }

  onFileSelected(event: Event, slot: DocumentSlot): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) {
      return;
    }
    this.error.set(null);
    this.message.set(null);

    const extension = file.name.includes('.') ? file.name.split('.').pop()!.toLowerCase() : '';
    if (!ALLOWED_EXTENSIONS.includes(extension)) {
      this.error.set('Upload files in PDF, JPEG, or PNG format only.');
      return;
    }
    if (file.size > MAX_FILE_SIZE_BYTES) {
      this.error.set('Each uploaded file must not exceed 10 MB.');
      return;
    }

    const replacing = Boolean(this.documents()[slot.type]);
    this.uploading.set(slot.type);
    this.onboarding.uploadDocument(slot.type, file).subscribe({
      next: (session) => {
        this.uploading.set(null);
        this.documents.set({ ...session.documents });
        this.message.set(
          replacing ? 'Document replaced and verified.' : 'Document uploaded and verified.',
        );
      },
      error: (err) => {
        this.uploading.set(null);
        this.error.set(extractApiErrorMessage(err, 'Unable to upload the document. Please retry.'));
      },
    });
  }

  submit(): void {
    this.error.set(null);
    this.message.set(null);
    const docs = this.documents();
    if (!docs.CERTIFICATE_OF_INCORPORATION) {
      this.error.set('Upload the Certificate of incorporation before submitting.');
      return;
    }
    if (!docs.IDENTITY_DOCUMENT) {
      this.error.set(
        'Upload an identity document for a beneficial owner or authorised signatory before submitting.',
      );
      return;
    }

    this.submitting.set(true);
    this.onboarding.submit().subscribe({
      next: (confirmation) => {
        this.submitting.set(false);
        this.confirmed.emit(confirmation);
      },
      error: (err) => {
        this.submitting.set(false);
        this.error.set(
          extractApiErrorMessage(
            err,
            'Submission failed due to a temporary system error. Retry submitting the application.',
          ),
        );
      },
    });
  }
}
