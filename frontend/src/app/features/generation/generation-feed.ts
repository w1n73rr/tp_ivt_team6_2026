import { Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { BackgroundGeneration } from './background-generation';
import { generationFailure, generationStage, generationStep } from './generation-status';

@Component({
  selector: 'app-generation-feed', imports: [RouterLink],
  template: `@if (jobs().length || (!toast() && (feed.error() || full()))) {
    <section class="feed" [class.toast-stack]="toast()" aria-label="Генерация тестов">
      @if (!toast()) { <h2>{{ jobId() ? 'Текущая задача' : 'Генерация тестов' }}</h2> }
      @if (!toast() && feed.loading()) { <p role="status">Проверяем состояние генерации…</p> }
      @if (!toast() && feed.error()) { <p role="status">{{ feed.error() }} <button (click)="feed.reload()">Повторить</button></p> }
      @if (full() && !feed.loading() && !feed.error() && !jobs().length) { <p>Пока нет задач генерации.</p> }
      @for (item of jobs(); track item.job.id) {
        <article [class.failed]="item.job.status === 'FAILED'" [class.ready]="item.job.status === 'COMPLETED'" aria-live="polite">
          <div class="job-heading"><h3>{{ item.parameters.name }}</h3>
            @if (toast()) { <button type="button" class="dismiss" aria-label="Скрыть уведомление" (click)="feed.dismiss(item.job.id)">Закрыть</button> }
          </div>
          @if (!toast()) { <p>{{ item.parameters.questionCount }} вопросов · {{ difficulties[item.parameters.difficulty] }} · {{ types[item.parameters.questionType] }}</p> }
          @if (item.job.status === 'FAILED') {
            <p><b>Не удалось создать тест</b></p><p>{{ failure(item.job.error?.code) }}</p>
          } @else if (item.job.status === 'COMPLETED') {
            <p><b>Тест готов</b></p>
          } @else {
            <p>{{ stage(item.job) }}</p>
            @if (!toast()) { <ol aria-label="Этапы создания теста">@for (label of steps; track label; let i = $index) {
              <li [class.current]="i === step(item.job)" [class.done]="i < step(item.job)" [attr.aria-current]="i === step(item.job) ? 'step' : null">{{ i + 1 }}. {{ label }}</li>
            }</ol> }
          }
          <div class="links">
            @if (toast() && feed.error()) { <p role="status">Статус временно не обновляется. Проверяем связь.</p> }
            @if (item.job.status === 'COMPLETED' && item.job.quizId) {
              <a class="primary" routerLink="/tests" [queryParams]="{test: item.job.quizId}">Перейти к тесту</a>
            }
            <a [routerLink]="['/generation-jobs', item.job.id]">Текущее состояние</a>
          </div>
        </article>
      }
    </section>
  }`,
  styleUrl: './generation-feed.scss',
})
export class GenerationFeed {
  readonly feed = inject(BackgroundGeneration);
  readonly full = input(false);
  readonly toast = input(false);
  readonly jobId = input<string | null>(null);
  readonly stage = generationStage; readonly failure = generationFailure; readonly step = generationStep;
  readonly steps = ['Подготовка', 'Генерация', 'Проверка и сохранение'];
  readonly difficulties = {EASY:'Лёгкая сложность',MEDIUM:'Средняя сложность',HARD:'Сложный уровень'};
  readonly types = {SINGLE_CHOICE:'Один ответ',MULTIPLE_CHOICE:'Несколько ответов',TRUE_FALSE:'Верно/неверно'};
  terminal(status: string) { return status === 'COMPLETED' || status === 'FAILED'; }
  readonly jobs = computed(() => {
    const items = this.feed.items().filter(item => this.jobId() ? item.job.id === this.jobId()
      : !this.toast() || !this.feed.dismissed().includes(item.job.id) && (this.feed.notifications()?.includes(item.job.id) ?? false));
    return this.toast() ? items.slice(0, 3) : items;
  });
}
