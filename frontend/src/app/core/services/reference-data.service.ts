import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, shareReplay } from 'rxjs';
import { ReferenceData } from '../models/onboarding.models';

@Injectable({ providedIn: 'root' })
export class ReferenceDataService {
  private readonly http = inject(HttpClient);
  private cached$?: Observable<ReferenceData>;

  getReferenceData(): Observable<ReferenceData> {
    if (!this.cached$) {
      this.cached$ = this.http
        .get<ReferenceData>('/api/reference-data')
        .pipe(shareReplay(1));
    }
    return this.cached$;
  }
}
