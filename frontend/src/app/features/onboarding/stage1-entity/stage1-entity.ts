import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import {
  CorporateEntity,
  OnboardingSession,
  ReferenceData,
} from '../../../core/models/onboarding.models';
import { OnboardingService, extractApiErrorMessage } from '../../../core/services/onboarding.service';

@Component({
  selector: 'app-stage1-entity',
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  templateUrl: './stage1-entity.html',
})
export class Stage1Entity implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly onboarding = inject(OnboardingService);

  readonly session = input.required<OnboardingSession>();
  readonly referenceData = input.required<ReferenceData>();

  readonly saved = output<{ session: OnboardingSession; nextStep: number }>();
  readonly back = output<void>();

  readonly error = signal<string | null>(null);
  readonly busy = signal(false);

  readonly form = this.fb.nonNullable.group({
    legalName: ['', Validators.required],
    tradingName: [''],
    legalForm: ['', Validators.required],
    countryOfIncorporation: ['', Validators.required],
    companyRegistrationNumber: ['', Validators.required],
    lei: ['', Validators.pattern(/^[A-Za-z0-9]{20}$/)],
    vatNumber: ['', Validators.required],
    registeredStreetAddress: ['', Validators.required],
    registeredPostalCode: ['', Validators.required],
    registeredCity: ['', Validators.required],
    registeredCountry: ['', Validators.required],
    naceCode: ['', Validators.required],
  });

  ngOnInit(): void {
    const entity = this.session().corporateEntity;
    if (entity) {
      this.form.patchValue({
        legalName: entity.legalName ?? '',
        tradingName: entity.tradingName ?? '',
        legalForm: entity.legalForm ?? '',
        countryOfIncorporation: entity.countryOfIncorporation ?? '',
        companyRegistrationNumber: entity.companyRegistrationNumber ?? '',
        lei: entity.lei ?? '',
        vatNumber: entity.vatNumber ?? '',
        registeredStreetAddress: entity.registeredStreetAddress ?? '',
        registeredPostalCode: entity.registeredPostalCode ?? '',
        registeredCity: entity.registeredCity ?? '',
        registeredCountry: entity.registeredCountry ?? '',
        naceCode: entity.naceCode ?? '',
      });
    }
  }

  leiErrorMessage(): string | null {
    const value = (this.form.controls.lei.value ?? '').trim();
    if (!value || this.form.controls.lei.valid) {
      return null;
    }
    if (value.length !== 20) {
      return 'Legal Entity Identifier must contain exactly 20 alphanumeric characters.';
    }
    return 'Legal Entity Identifier must contain letters and digits only.';
  }

  submit(): void {
    this.error.set(null);
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      this.error.set(
        this.leiErrorMessage() ??
          'Complete all mandatory corporate entity details before continuing.',
      );
      return;
    }
    this.busy.set(true);
    const payload = this.form.getRawValue() as CorporateEntity;
    this.onboarding.saveStage1(payload).subscribe({
      next: (session) => {
        this.busy.set(false);
        this.saved.emit({ session, nextStep: 2 });
      },
      error: (err) => {
        this.busy.set(false);
        this.error.set(
          extractApiErrorMessage(
            err,
            'Complete all mandatory corporate entity details before continuing.',
          ),
        );
      },
    });
  }
}
