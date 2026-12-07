import { DestroyRef, Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subject, catchError, exhaustMap, map, of, startWith, switchMap, timer } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { GenerationJob, GenerationSettings } from './generation-source';

export interface BackgroundJob {
  job: GenerationJob;
  parameters: GenerationSettings & { materialId: string; name: string; language: string };
}

/** Server-owned recovery; no private job snapshots survive logout in client storage. */
@Injectable({ providedIn: 'root' })
export class BackgroundGeneration {
  private readonly auth = inject(AuthService);
  private readonly http = inject(HttpClient);
  private readonly refresh = new Subject<void>();
  readonly items = signal<BackgroundJob[]>([]);
  readonly error = signal('');
  readonly loading = signal(false);
  readonly dismissed = signal<string[]>([]);
  readonly notifications = signal<string[]>([]);
  private received = false;
  headers() { return new HttpHeaders({ Authorization: `Bearer ${this.auth.token ?? ''}` }); }
  recover() { return this.http.get<{items: BackgroundJob[]}>('/api/generation-jobs', {headers: this.headers()}); }
  constructor() {
    this.auth.sessionChanges.pipe(startWith(undefined), switchMap(() => {
      this.items.set([]); this.error.set(''); this.dismissed.set([]); this.notifications.set([]); this.received = false;
      if (!this.auth.token) { this.loading.set(false); return of(null); }
      const revision = this.auth.sessionRevision;
      this.loading.set(true);
      return this.refresh.pipe(startWith(undefined), switchMap(() => timer(0, 4000)), exhaustMap(() =>
        this.http.get<{ items: BackgroundJob[] }>('/api/generation-jobs', { headers: this.headers() }).pipe(
          map(result => {
            if (!Array.isArray(result?.items) || result.items.some(item => !item?.job?.id || !Number.isInteger(item.job.version)
              || !['QUEUED','RUNNING','COMPLETED','FAILED'].includes(item.job.status) || !item.parameters
              || typeof item.parameters.name !== 'string' || item.parameters.materialId !== item.job.materialId)) {
              throw new Error('Invalid generation snapshot');
            }
            return result;
          }),
          catchError((e: unknown) => {
            if (revision !== this.auth.sessionRevision) return of(null);
            if (e instanceof HttpErrorResponse && [401, 403].includes(e.status)) this.items.set([]);
            this.error.set('Не удалось обновить статусы. Генерация может продолжаться. Повторяем проверку связи.');
            this.loading.set(false); return of(null);
          }),
        )),
      );
    }), takeUntilDestroyed(inject(DestroyRef))).subscribe(result => {
      if (!result) return;
      const oldItems = this.items();
      const transitioned = result.items.filter(item => oldItems.some(previous => previous.job.id === item.job.id
        && previous.job.status !== item.job.status)).map(item => item.job.id);
      this.dismissed.update(ids => ids.filter(id => !transitioned.includes(id)));
      const changed = result.items.filter(item => {
        const previous = oldItems.find(v => v.job.id === item.job.id);
        return item.job.status === 'QUEUED' || item.job.status === 'RUNNING'
          || this.received && (!previous || previous.job.status !== item.job.status);
      }).map(v => v.job.id);
      this.notifications.update(ids => [...new Set([...ids, ...changed])]);
      this.received = true;
      this.items.update(old => result.items.map(item => {
        const previous = old.find(v => v.job.id === item.job.id);
        return previous && previous.job.version > item.job.version ? previous : item;
      }));
      this.loading.set(false); this.error.set('');
    });
  }
  reload() { this.refresh.next(); }
  dismiss(id: string) { this.dismissed.update(ids => [...ids, id]); }
}
