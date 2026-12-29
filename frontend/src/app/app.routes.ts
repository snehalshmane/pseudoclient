import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    redirectTo: 'onboarding',
  },
  {
    path: 'onboarding',
    loadComponent: () =>
      import('./features/onboarding/onboarding-wizard/onboarding-wizard').then(
        (m) => m.OnboardingWizard,
      ),
  },
  {
    path: '**',
    redirectTo: 'onboarding',
  },
];
