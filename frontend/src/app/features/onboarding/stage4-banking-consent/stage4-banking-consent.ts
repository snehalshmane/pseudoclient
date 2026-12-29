import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import {
  BankingProfileConsent,
  OnboardingSession,
  ReferenceData,
} from '../../../core/models/onboarding.models';
import { OnboardingService, extractApiErrorMessage } from '../../../core/services/onboarding.service';

@Component({
  selector: 'app-stage4-banking-consent',
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatButtonModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  templateUrl: './stage4-banking-consent.html',
  styleUrl: './stage4-banking-consent.scss',
})
export class Stage4BankingConsent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly onboarding = inject(OnboardingService);

  readonly session = input.required<OnboardingSession>();
  readonly referenceData = input.required<ReferenceData>();

  readonly saved = output<{ session: OnboardingSession; nextStep: number }>();
  readonly back = output<void>();

  readonly error = signal<string | null>(null);
  readonly busy = signal(false);

  readonly form = this.fb.group({
    expectedAnnualTurnover: [null as number | null, [Validators.required, Validators.min(0.01)]],
    primaryTransactionCountries: [[] as string[], Validators.required],
    sourceOfFunds: ['', [Validators.required, Validators.maxLength(500)]],
    privacyNoticeAcknowledged: [false, Validators.requiredTrue],
    dataProcessingConsent: [false, Validators.requiredTrue],
  });

  ngOnInit(): void {
    const banking = this.session().bankingProfile;
    if (banking) {
      this.form.patchValue({
        expectedAnnualTurnover: Number(banking.expectedAnnualTurnover),
        primaryTransactionCountries: [...(banking.primaryTransactionCountries ?? [])],
        sourceOfFunds: banking.sourceOfFunds ?? '',
        privacyNoticeAcknowledged: banking.privacyNoticeAcknowledged ?? false,
        dataProcessingConsent: banking.dataProcessingConsent ?? false,
      });
    }
  }

  get selectedCountries(): string[] {
    return this.form.controls.primaryTransactionCountries.value ?? [];
  }

  get sourceLength(): number {
    return (this.form.controls.sourceOfFunds.value ?? '').length;
  }

  removeCountry(country: string): void {
    const next = this.selectedCountries.filter((value) => value !== country);
    this.form.controls.primaryTransactionCountries.setValue(next);
    this.form.controls.primaryTransactionCountries.markAsTouched();
  }

  submit(): void {
    this.error.set(null);
    this.form.markAllAsTouched();
    const controls = this.form.controls;

    if (controls.expectedAnnualTurnover.invalid) {
      this.error.set('Expected annual turnover must be greater than 0.00 EUR.');
      return;
    }
    if (this.selectedCountries.length === 0) {
      this.error.set('Select at least one primary transaction country.');
      return;
    }
    if (controls.sourceOfFunds.hasError('required')) {
      this.error.set('Source of funds is required.');
      return;
    }
    if (controls.sourceOfFunds.hasError('maxlength')) {
      this.error.set('Source of funds must not exceed 500 characters.');
      return;
    }
    if (!controls.privacyNoticeAcknowledged.value) {
      this.error.set('Acknowledge the GDPR privacy notice before continuing.');
      return;
    }
    if (!controls.dataProcessingConsent.value) {
      this.error.set('Provide explicit data processing consent before continuing.');
      return;
    }

    const raw = this.form.getRawValue();
    const payload: BankingProfileConsent = {
      expectedAnnualTurnover: Number(raw.expectedAnnualTurnover),
      primaryTransactionCountries: raw.primaryTransactionCountries ?? [],
      sourceOfFunds: (raw.sourceOfFunds ?? '').trim(),
      privacyNoticeAcknowledged: raw.privacyNoticeAcknowledged ?? false,
      dataProcessingConsent: raw.dataProcessingConsent ?? false,
    };

    this.busy.set(true);
    this.onboarding.saveStage4(payload).subscribe({
      next: (session) => {
        this.busy.set(false);
        this.saved.emit({ session, nextStep: 5 });
      },
      error: (err) => {
        this.busy.set(false);
        this.error.set(extractApiErrorMessage(err, 'Unable to save the banking profile.'));
      },
    });
  }
}
