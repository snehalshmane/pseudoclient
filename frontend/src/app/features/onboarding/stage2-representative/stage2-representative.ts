import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import {
  AuthorisedRepresentative,
  OnboardingSession,
  ReferenceData,
} from '../../../core/models/onboarding.models';
import { isoToDisplayDate } from '../../../core/date-utils';
import { OnboardingService, extractApiErrorMessage } from '../../../core/services/onboarding.service';

@Component({
  selector: 'app-stage2-representative',
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  templateUrl: './stage2-representative.html',
})
export class Stage2Representative implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly onboarding = inject(OnboardingService);

  readonly session = input.required<OnboardingSession>();
  readonly referenceData = input.required<ReferenceData>();

  readonly saved = output<{ session: OnboardingSession; nextStep: number }>();
  readonly back = output<void>();

  readonly error = signal<string | null>(null);
  readonly busy = signal(false);

  readonly form = this.fb.nonNullable.group({
    fullLegalName: ['', Validators.required],
    roleOrTitle: ['', Validators.required],
    dateOfBirth: ['', [Validators.required, Validators.pattern(/^\d{2}\/\d{2}\/\d{4}$/)]],
    nationality: ['', Validators.required],
    streetAddress: ['', Validators.required],
    postalCode: ['', Validators.required],
    city: ['', Validators.required],
    country: ['', Validators.required],
    workEmail: ['', [Validators.required, Validators.email]],
    telephoneNumber: ['', [Validators.required, Validators.pattern(/^\+[0-9 ()-]{6,}$/)]],
  });

  ngOnInit(): void {
    const representative = this.session().representative;
    if (representative) {
      this.form.patchValue({
        fullLegalName: representative.fullLegalName ?? '',
        roleOrTitle: representative.roleOrTitle ?? '',
        dateOfBirth: isoToDisplayDate(representative.dateOfBirth),
        nationality: representative.nationality ?? '',
        streetAddress: representative.streetAddress ?? '',
        postalCode: representative.postalCode ?? '',
        city: representative.city ?? '',
        country: representative.country ?? '',
        workEmail: representative.workEmail ?? '',
        telephoneNumber: representative.telephoneNumber ?? '',
      });
    }
  }

  submit(): void {
    this.error.set(null);
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      const controls = this.form.controls;
      let message = 'Complete all mandatory authorised representative details before continuing.';
      if (controls.dateOfBirth.invalid) {
        message = 'Enter the date of birth in dd/MM/yyyy format.';
      } else if (controls.workEmail.invalid) {
        message = 'Enter a valid work email address.';
      } else if (controls.telephoneNumber.invalid) {
        message = 'Enter the telephone number in international format starting with +.';
      }
      this.error.set(message);
      return;
    }
    this.busy.set(true);
    const payload = this.form.getRawValue() as AuthorisedRepresentative;
    this.onboarding.saveStage2(payload).subscribe({
      next: (session) => {
        this.busy.set(false);
        this.saved.emit({ session, nextStep: 3 });
      },
      error: (err) => {
        this.busy.set(false);
        this.error.set(
          extractApiErrorMessage(
            err,
            'Complete all mandatory authorised representative details before continuing.',
          ),
        );
      },
    });
  }
}
