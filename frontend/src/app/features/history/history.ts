import { formatScore, formatPercent } from '../../core/score-format';
import { DatePipe } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { catchError, map, of, startWith, Subject, switchMap, takeUntil } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { MaterialsShell } from '../materials/materials-shell';

interface HistoryItem {
  id: string;
  quiz: { name: string; materialName: string; subjectName: string; questionCount: number };
  completedAt: string;
  score: number;
  scorePercent: number;
  quizAvailable: boolean;
}
interface HistoryPage { items: HistoryItem[]; page: number; size: number; totalElements: number }
type State = { kind: 'loading' | 'error' | 'auth' } | { kind: 'ready'; data: HistoryPage };

@Component({
  imports: [MaterialsShell, RouterLink, DatePipe],
  templateUrl: './history.html',
  styleUrl: './history.scss',
})
export class HistoryPageComponent {
  readonly formatScore = formatScore;
  readonly formatPercent = formatPercent;
  readonly state = signal<State>({ kind: 'loading' });
  readonly requestedPage = signal(0);
  private readonly load = new Subject<number>();

  constructor() {
    const auth = inject(AuthService);
    const http = inject(HttpClient);
    auth.sessionChanges.pipe(takeUntilDestroyed()).subscribe(() => {
      this.state.set({ kind: 'auth' });
      this.requestedPage.set(0);
    });
    this.load.pipe(
      startWith(0),
      switchMap(page => http.get<HistoryPage>('/api/attempts', { params: { page, size: 20 } }).pipe(
        map((data): State => ({ kind: 'ready', data })),
        catchError((error: HttpErrorResponse) => of<State>({
          kind: error.status === 401 ? 'auth' : 'error',
        })),
        startWith<State>({ kind: 'loading' }),
      )),
      takeUntil(auth.sessionChanges),
      takeUntilDestroyed(),
    ).subscribe(state => this.state.set(state));
  }

  openPage(page: number): void {
    this.requestedPage.set(page);
    this.load.next(page);
  }
}
