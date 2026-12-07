import { Component, DestroyRef, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MaterialsShell } from '../materials/materials-shell';
import { GenerationFeed } from './generation-feed';
import { BackgroundGeneration } from './background-generation';
import { GENERATION_SOURCE } from './generation-source';
import { createRequestKey } from '../../core/request-key';
import { finalize, takeUntil } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';

@Component({
  imports: [MaterialsShell, GenerationFeed, RouterLink],
  styleUrl: './generation-feed.scss',
  template: `<app-materials-shell active="materials" [generationNotifications]="false">
    <div class="job-page"><p class="breadcrumb">Мои материалы / Генерация теста</p>
    <h1>Состояние генерации</h1><p>Здесь сохраняется текущий статус и результат создания теста.</p><app-generation-feed [full]="true" [jobId]="id()" />
    @if (feed.items().find(matches); as item) {
      @if (item.job.status === 'FAILED') {
        <p>Материал и параметры сохранены. Повтор создаст новую задачу.</p>
        <button class="primary" type="button" [disabled]="sending()" (click)="retry()">{{ sending() ? 'Отправляем…' : 'Повторить генерацию' }}</button>
        <a [routerLink]="['/materials', item.parameters.materialId, 'generate']" [queryParams]="{fromJob: id()}">К настройкам</a>
      }
    }
    @if (!feed.loading() && !feed.error() && !feed.items().find(matches)) { <p role="status">Задача недоступна в последних генерациях. Проверьте раздел «Тесты» или вернитесь к материалу.</p> }
    @if (error()) { <p role="alert">{{ error() }}</p> }
    <a routerLink="/dashboard">На главную</a></div>
  </app-materials-shell>`,
})
export class GenerationJobPage {
  readonly feed = inject(BackgroundGeneration);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly source = inject(GENERATION_SOURCE);
  private readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);
  readonly id = signal('');
  readonly matches = (item: {job: {id: string}}) => item.job.id === this.id();
  readonly sending = signal(false); readonly error = signal('');
  private key?: string;
  constructor() {
    this.route.paramMap.pipe(takeUntilDestroyed()).subscribe(params => {
      this.id.set(params.get('jobId') ?? ''); this.error.set(''); this.key = undefined;
    });
  }
  retry() {
    const item = this.feed.items().find(this.matches);
    if (!item || item.job.status !== 'FAILED' || this.sending()) return;
    this.key ??= createRequestKey(); this.sending.set(true); this.error.set('');
    this.source.start(item.parameters.materialId, item.parameters, item.parameters.name, this.key)
      .pipe(takeUntil(this.auth.sessionChanges), takeUntilDestroyed(this.destroyRef), finalize(() => this.sending.set(false))).subscribe({
        next: job => { if ('id' in job) { this.feed.reload(); void this.router.navigate(['/generation-jobs', job.id]); } },
        error: () => this.error.set('Не удалось подтвердить запуск. Повторите запрос: повторное нажатие не создаст дубль.'),
      });
  }
}
