import { Component, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { ConfirmationResponse } from '../../../core/models/onboarding.models';

@Component({
  selector: 'app-confirmation-view',
  imports: [MatButtonModule, MatIconModule],
  templateUrl: './confirmation-view.html',
  styleUrl: './confirmation-view.scss',
})
export class ConfirmationView {
  readonly confirmation = input.required<ConfirmationResponse>();
  readonly startNew = output<void>();
}
