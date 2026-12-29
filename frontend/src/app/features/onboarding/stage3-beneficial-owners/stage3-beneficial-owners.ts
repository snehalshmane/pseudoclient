import { CommonModule } from '@angular/common';
import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { switchMap } from 'rxjs';
import {
  BeneficialOwner,
  BeneficialOwnerPayload,
  OnboardingSession,
  PepDeclaration,
  ReferenceData,
  SeniorManagingOfficial,
} from '../../../core/models/onboarding.models';
import { isoToDisplayDate } from '../../../core/date-utils';
import { OnboardingService, extractApiErrorMessage } from '../../../core/services/onboarding.service';

@Component({
  selector: 'app-stage3-beneficial-owners',
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatButtonModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatInputModule,
    MatProgressBarModule,
    MatSelectModule,
  ],
  templateUrl: './stage3-beneficial-owners.html',
  styleUrl: './stage3-beneficial-owners.scss',
})
export class Stage3BeneficialOwners implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly onboarding = inject(OnboardingService);

  readonly session = input.required<OnboardingSession>();
  readonly referenceData = input.required<ReferenceData>();

  readonly saved = output<{ session: OnboardingSession; nextStep: number }>();
  readonly back = output<void>();

  readonly declaration = signal(false);
  readonly owners = signal<BeneficialOwner[]>([]);
  readonly combinedOwnership = computed(() =>
    this.owners().reduce((total, owner) => total + Number(owner.ownershipPercentage ?? 0), 0),
  );

  readonly showOwnerForm = signal(false);
  readonly editingId = signal<string | null>(null);
  readonly error = signal<string | null>(null);
  readonly ownerError = signal<string | null>(null);
  readonly message = signal<string | null>(null);
  readonly busy = signal(false);

  readonly smoForm = this.fb.nonNullable.group({
    fullLegalName: ['', Validators.required],
    dateOfBirth: ['', [Validators.required, Validators.pattern(/^\d{2}\/\d{2}\/\d{4}$/)]],
    nationality: ['', Validators.required],
    countryOfResidence: ['', Validators.required],
    roleOrPosition: ['', Validators.required],
    pepDeclaration: ['No', Validators.required],
  });

  readonly ownerForm = this.fb.group({
    fullLegalName: ['', Validators.required],
    dateOfBirth: ['', [Validators.required, Validators.pattern(/^\d{2}\/\d{2}\/\d{4}$/)]],
    nationality: ['', Validators.required],
    countryOfResidence: ['', Validators.required],
    ownershipPercentage: [null as number | null, [Validators.required, Validators.min(25), Validators.max(100)]],
    pepDeclaration: ['No', Validators.required],
  });

  ngOnInit(): void {
    this.applySession(this.session());
    const official = this.session().seniorManagingOfficial;
    if (official) {
      this.smoForm.patchValue({
        fullLegalName: official.fullLegalName ?? '',
        dateOfBirth: isoToDisplayDate(official.dateOfBirth),
        nationality: official.nationality ?? '',
        countryOfResidence: official.countryOfResidence ?? '',
        roleOrPosition: official.roleOrPosition ?? '',
        pepDeclaration: official.pepDeclaration ?? 'No',
      });
    }
  }

  displayDate(isoDate: string): string {
    return isoToDisplayDate(isoDate);
  }

  private applySession(session: OnboardingSession): void {
    this.declaration.set(session.noNaturalPersonHolds25Percent);
    this.owners.set(session.beneficialOwners ?? []);
  }

  onDeclarationChange(checked: boolean): void {
    this.error.set(null);
    this.message.set(null);
    const previous = this.declaration();
    this.declaration.set(checked);
    this.busy.set(true);
    this.onboarding.saveOwnershipDeclaration(checked, null).subscribe({
      next: (session) => {
        this.busy.set(false);
        this.applySession(session);
        if (!checked) {
          this.smoForm.reset({ fullLegalName: '', dateOfBirth: '', nationality: '', countryOfResidence: '', roleOrPosition: '', pepDeclaration: 'No' });
        }
      },
      error: (err) => {
        this.busy.set(false);
        this.declaration.set(previous);
        this.error.set(extractApiErrorMessage(err, 'Unable to update the ownership declaration.'));
      },
    });
  }

  openAddOwner(): void {
    this.editingId.set(null);
    this.ownerForm.reset({
      fullLegalName: '',
      dateOfBirth: '',
      nationality: '',
      countryOfResidence: '',
      ownershipPercentage: null,
      pepDeclaration: 'No',
    });
    this.ownerError.set(null);
    this.message.set(null);
    this.showOwnerForm.set(true);
  }

  editOwner(owner: BeneficialOwner): void {
    this.editingId.set(owner.id);
    this.ownerForm.reset({
      fullLegalName: owner.fullLegalName,
      dateOfBirth: isoToDisplayDate(owner.dateOfBirth),
      nationality: owner.nationality,
      countryOfResidence: owner.countryOfResidence,
      ownershipPercentage: Number(owner.ownershipPercentage),
      pepDeclaration: owner.pepDeclaration,
    });
    this.ownerError.set(null);
    this.message.set(null);
    this.showOwnerForm.set(true);
  }

  cancelOwnerForm(): void {
    this.showOwnerForm.set(false);
    this.editingId.set(null);
    this.ownerError.set(null);
  }

  saveOwner(): void {
    this.ownerError.set(null);
    this.message.set(null);
    this.ownerForm.markAllAsTouched();
    if (this.ownerForm.invalid) {
      const controls = this.ownerForm.controls;
      let message = 'Complete all mandatory beneficial owner fields.';
      if (controls.dateOfBirth.invalid) {
        message = 'Enter the date of birth in dd/MM/yyyy format.';
      } else if (controls.ownershipPercentage.hasError('min')) {
        message = 'Each declared beneficial owner must hold at least 25.00% ownership or control.';
      } else if (controls.ownershipPercentage.hasError('max')) {
        message = 'Ownership percentage must not exceed 100.00%.';
      }
      this.ownerError.set(message);
      return;
    }

    const raw = this.ownerForm.getRawValue();
    const payload: BeneficialOwnerPayload = {
      fullLegalName: (raw.fullLegalName ?? '').trim(),
      dateOfBirth: (raw.dateOfBirth ?? '').trim(),
      nationality: raw.nationality ?? '',
      countryOfResidence: raw.countryOfResidence ?? '',
      ownershipPercentage: Number(raw.ownershipPercentage),
      pepDeclaration: (raw.pepDeclaration ?? 'No') as PepDeclaration,
    };

    const editingId = this.editingId();
    const othersTotal = this.owners()
      .filter((owner) => owner.id !== editingId)
      .reduce((total, owner) => total + Number(owner.ownershipPercentage ?? 0), 0);
    if (Math.round((othersTotal + payload.ownershipPercentage) * 100) / 100 > 100) {
      this.ownerError.set('Combined ownership across all beneficial owners must not exceed 100.00%.');
      return;
    }

    this.busy.set(true);
    const request$ = editingId
      ? this.onboarding.updateBeneficialOwner(editingId, payload)
      : this.onboarding.addBeneficialOwner(payload);
    request$.subscribe({
      next: (session) => {
        this.busy.set(false);
        this.applySession(session);
        this.showOwnerForm.set(false);
        this.editingId.set(null);
        this.message.set(
          editingId
            ? 'Beneficial owner updated.'
            : 'Beneficial owner added to the onboarding application.',
        );
      },
      error: (err) => {
        this.busy.set(false);
        this.ownerError.set(extractApiErrorMessage(err, 'Unable to save the beneficial owner.'));
      },
    });
  }

  removeOwner(owner: BeneficialOwner): void {
    this.error.set(null);
    this.message.set(null);
    this.busy.set(true);
    this.onboarding.removeBeneficialOwner(owner.id).subscribe({
      next: (session) => {
        this.busy.set(false);
        this.applySession(session);
        if (this.editingId() === owner.id) {
          this.cancelOwnerForm();
        }
        this.message.set('Beneficial owner removed.');
      },
      error: (err) => {
        this.busy.set(false);
        this.error.set(extractApiErrorMessage(err, 'Unable to remove the beneficial owner.'));
      },
    });
  }

  continue(): void {
    this.error.set(null);
    if (this.declaration()) {
      this.continueWithSeniorManagingOfficial();
      return;
    }
    if (this.owners().length === 0) {
      this.error.set(
        'Add at least one beneficial owner or declare that no natural person holds 25.00% or more ownership.',
      );
      return;
    }
    this.busy.set(true);
    this.onboarding.completeStage3().subscribe({
      next: (session) => {
        this.busy.set(false);
        this.saved.emit({ session, nextStep: 4 });
      },
      error: (err) => {
        this.busy.set(false);
        this.error.set(extractApiErrorMessage(err, 'Unable to continue to the banking profile.'));
      },
    });
  }

  private continueWithSeniorManagingOfficial(): void {
    this.smoForm.markAllAsTouched();
    if (this.smoForm.invalid) {
      this.error.set(
        this.smoForm.controls.dateOfBirth.invalid
          ? 'Enter the date of birth in dd/MM/yyyy format.'
          : 'Complete all mandatory senior managing official details before continuing.',
      );
      return;
    }
    const raw = this.smoForm.getRawValue();
    const payload: SeniorManagingOfficial = {
      fullLegalName: raw.fullLegalName.trim(),
      dateOfBirth: raw.dateOfBirth.trim(),
      nationality: raw.nationality,
      countryOfResidence: raw.countryOfResidence,
      roleOrPosition: raw.roleOrPosition.trim(),
      pepDeclaration: raw.pepDeclaration as PepDeclaration,
    };
    this.busy.set(true);
    this.onboarding
      .saveOwnershipDeclaration(true, payload)
      .pipe(switchMap(() => this.onboarding.completeStage3()))
      .subscribe({
        next: (session) => {
          this.busy.set(false);
          this.applySession(session);
          this.saved.emit({ session, nextStep: 4 });
        },
        error: (err) => {
          this.busy.set(false);
          this.error.set(
            extractApiErrorMessage(err, 'Unable to continue to the banking profile.'),
          );
        },
      });
  }
}
