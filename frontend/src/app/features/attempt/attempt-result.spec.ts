import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { BehaviorSubject } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { AttemptResultPage, formatDuration } from './attempt-result';

it('formats elapsed time without wrapping hours', () => {
  expect(formatDuration(765)).toBe('12:45');
  expect(formatDuration(3599)).toBe('59:59');
  expect(formatDuration(3600)).toBe('01:00:00');
  expect(formatDuration(90061)).toBe('25:01:01');
});

it('shows server counts, clears on route changes and distinguishes result errors', () => {
  const params = new BehaviorSubject(convertToParamMap({ attemptId: 'a' }));
  TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
    { provide: ActivatedRoute, useValue: { paramMap: params } }] });
  const fixture = TestBed.createComponent(AttemptResultPage);
  const page = fixture.componentInstance;
  const http = TestBed.inject(HttpTestingController);
  const request = (id: string) => http.expectOne('/api/attempts/' + id + '/result');
  request('a').flush({
    attemptId: 'a', quiz: { name: 'Личный тест' }, score: 2.5, scorePercent: 50, totalQuestions: 5,
    correctCount: 2, incorrectCount: 1, skippedCount: 2, durationSeconds: 765,
    items: [{
      question: { id: 'q1', position: 1, text: 'Вопрос', options: [{ id: 'right', text: 'Верный вариант' }] },
      selectedOptionIds: [], correctOptionIds: ['right'], outcome: 'SKIPPED', score: 0,
    }],
  });
  fixture.detectChanges();
  expect([...fixture.nativeElement.querySelectorAll('dd')].map((node: Element) => node.textContent))
    .toEqual(['2', '1', '2', '5', '12:45', '—', '—', '—']);
  expect(fixture.nativeElement.querySelector('.ring strong').textContent).toContain('50,0%');
  expect(fixture.nativeElement.querySelector('.score p').textContent).toContain('2,50');
  expect(fixture.nativeElement.querySelector('.badge').textContent).toContain('Пропущено · 0,00 / 1');
  expect(fixture.nativeElement.querySelector('.question.skipped .selected')).toBeNull();
  expect(fixture.nativeElement.querySelector('.question.skipped .empty').textContent).toContain('Не отвечено');
  expect(fixture.nativeElement.querySelector('.question .expected').textContent).toContain('Верный вариант');
  params.next(convertToParamMap({ attemptId: 'b' }));
  expect(page.state()).toEqual({ kind: 'loading' });
  for (const [status, kind] of [[409, 'unfinished'], [404, 'unavailable'], [503, 'error']] as const) {
    request('b').flush({}, { status, statusText: kind });
    expect(page.state()).toEqual({ kind });
    if (status !== 503) page.retry.next();
  }
  http.verify();
});

it('blocks duplicate repeat requests and preserves the old result on error', () => {
  TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
    { provide: ActivatedRoute, useValue: { paramMap: new BehaviorSubject(convertToParamMap({ attemptId: 'old' })) } }] });
  vi.spyOn(TestBed.inject(AuthService), 'token', 'get').mockReturnValue('test-session');
  const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
  const page = TestBed.createComponent(AttemptResultPage).componentInstance;
  const http = TestBed.inject(HttpTestingController);
  http.expectOne('/api/attempts/old/result').flush({ attemptId: 'old', quiz: { id: 'quiz' }, items: [] });
  page.repeat('quiz');
  page.repeat('quiz');
  const url = '/api/quizzes/quiz/attempts';
  http.expectOne(url).flush({}, { status: 503, statusText: 'Unavailable' });
  expect(page.state().kind).toBe('ready');
  expect(page.repeatError()).toBe(true);
  page.repeat('quiz');
  http.expectOne(url).flush({ attempt: { id: 'active' } });
  expect(page.activeAttempt()).toBe('active');
  expect(navigate).not.toHaveBeenCalled();
  page.activeAttempt.set(null);
  page.repeat('quiz');
  http.expectOne(url).flush({ attempt: { id: 'new' } }, { status: 201, statusText: 'Created' });
  expect(navigate).toHaveBeenCalledWith(['/attempts', 'new']);
  http.verify();
});

it('shows all four multiple-choice option states using safe text and the server score', () => {
  TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
    { provide: ActivatedRoute, useValue: { paramMap: new BehaviorSubject(convertToParamMap({ attemptId: 'review' })) } }] });
  const fixture = TestBed.createComponent(AttemptResultPage);
  const http = TestBed.inject(HttpTestingController);
  http.expectOne('/api/attempts/review/result').flush({
    attemptId: 'review', quiz: { name: 'Тест' }, score: 0, scorePercent: 0, totalQuestions: 1,
    correctCount: 0, incorrectCount: 1, skippedCount: 0, durationSeconds: 35,
    items: [{
      question: { id: 'q', position: 1, type: 'MULTIPLE_CHOICE', text: 'Вопрос',
        options: ['a', 'b', 'c', 'd'].map(id => ({ id, text: '<img src=x>' + id })) },
      selectedOptionIds: ['a', 'b'], correctOptionIds: ['a', 'c'], outcome: 'INCORRECT', score: 0,
    }],
  });
  fixture.detectChanges();
  const options = [...fixture.nativeElement.querySelectorAll('.option-review .answer')] as HTMLElement[];
  expect(options).toHaveLength(4);
  expect(options.map(option => option.querySelector('small')?.textContent)).toEqual([
    'Выбран · верный', 'Выбран · неверный', 'Не выбран · верный', 'Не выбран · неверный',
  ]);
  expect(fixture.nativeElement.querySelector('img')).toBeNull();
  expect(fixture.nativeElement.querySelector('.badge').textContent).toContain('0 / 1');
  http.verify();
});
