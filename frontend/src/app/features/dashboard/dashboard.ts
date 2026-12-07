import { GenerationFeed } from '../generation/generation-feed';
import { Component, inject, signal, computed, LOCALE_ID } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { DatePipe, DecimalPipe, registerLocaleData } from '@angular/common';
import localeRu from '@angular/common/locales/ru';
import { catchError, map, of, startWith, Subject, switchMap, takeUntil } from 'rxjs';
import { MaterialsShell } from '../materials/materials-shell';
import { FigmaIcon } from '../materials/figma-icon';
import { AuthService } from '../../core/auth/auth.service';
import { DashboardApi, DashboardData } from './dashboard.api';
type State = {kind: 'loading' | 'error' | 'auth'} | {kind: 'ready'; data: DashboardData};
registerLocaleData(localeRu);
@Component({
  selector: 'app-dashboard', imports: [GenerationFeed, RouterLink, MaterialsShell, FigmaIcon, DatePipe, DecimalPipe],
  providers: [{provide: LOCALE_ID, useValue: 'ru'}],
  templateUrl: './dashboard.html', styleUrl: './dashboard.scss',
})
export class Dashboard {
  readonly state = signal<State>({kind: 'loading'});
  private readonly requests = new Subject<void>();
  readonly weeklyTotal = computed(() => {
    const s = this.state(); return s.kind === 'ready' ? s.data.activity.reduce((n, d) => n + d.completedAttempts, 0) : 0;
  });
  readonly peak = computed(() => {
    const s = this.state(); return s.kind === 'ready' ? Math.max(1, ...s.data.activity.map(d => d.completedAttempts)) : 1;
  });
  constructor() {
    const api = inject(DashboardApi); const auth = inject(AuthService);
    auth.sessionChanges.pipe(takeUntilDestroyed()).subscribe(() => this.state.set({kind: 'auth'}));
    this.requests.pipe(startWith(undefined), switchMap(() => api.summary().pipe(
      map((data): State => ({kind: 'ready', data})),
      catchError(() => of<State>({kind: 'error'})), startWith<State>({kind: 'loading'}),
      takeUntil(auth.sessionChanges),
    )), takeUntilDestroyed()).subscribe(s => this.state.set(s));
  }
  reload() { this.requests.next(); }
}
