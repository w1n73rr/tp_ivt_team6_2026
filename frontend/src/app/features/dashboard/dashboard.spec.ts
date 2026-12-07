import { signal } from '@angular/core';
import { BackgroundGeneration } from '../generation/background-generation';
import { DashboardApi, DashboardData } from './dashboard.api';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpErrorResponse } from '@angular/common/http';
import { routes } from '../../app.routes';
import { Dashboard } from './dashboard';
import { MaterialsApi } from '../materials/materials.api';
import { AuthService } from '../../core/auth/auth.service';
import { TESTS_SOURCE } from '../tests/tests-source';
import { of, Subject } from 'rxjs';

const emptyData: DashboardData = {materialCount: 0, quizCount: 0, questionCount: 0, completedAttemptCount: 0, timezone: 'UTC', activity: Array.from({length: 7}, (_, i) => ({date: `2026-12-0${i+1}`, completedAttempts: 0}))};

describe('Dashboard MVP', () => {
  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [{provide: BackgroundGeneration, useValue: {items: signal([]), error: signal(''), loading: signal(false), notifications: signal([]), dismissed: signal([]), reload: () => {}, dismiss: () => {}}}, provideRouter(routes), provideHttpClient(),
      { provide: TESTS_SOURCE, useValue: { demo: true, list: () => of({ items: [] }) } }] });
    vi.spyOn(TestBed.inject(DashboardApi), 'summary').mockReturnValue(of(emptyData));
    vi.spyOn(TestBed.inject(AuthService), 'token', 'get').mockReturnValue('test-session');
    vi.spyOn(TestBed.inject(MaterialsApi), 'list').mockReturnValue(of({ items: [] }));
  });
  afterEach(() => sessionStorage.clear());

  it.each([
    ['Мои материалы', '/materials', 'Мои материалы'],
    ['Загрузить материал', '/materials/upload', 'Загрузка материала'],
    ['Создать тест', '/materials', 'Мои материалы'],
    ['Открыть тесты', '/tests', 'Тесты'],
  ])('opens %s using a real link', async (label, path, title) => {
    const h = await RouterTestingHarness.create('/dashboard');
    const link = Array.from(h.routeNativeElement!.querySelectorAll<HTMLAnchorElement>('.actions a'))
      .find(a => a.querySelector('b')?.textContent === label)!;
    expect(link.getAttribute('href')).toBe(path);
    link.click();
    await h.fixture.whenStable();
    expect(TestBed.inject(Router).url).toBe(path);
    expect(h.routeNativeElement!.querySelector('h1')?.textContent).toBe(title);
  });

  it('shows only supported actions, the common menu and only floating generation notifications', async () => {
    const h = await RouterTestingHarness.create();
    await h.navigateByUrl('/dashboard', Dashboard);
    const root = h.routeNativeElement!;
    for (const text of ['Уведомления', 'тренировк', 'успеваемость', 'Пройдено тестов',
      'Изучено вопросов', 'Статистика пока недоступна', 'слабым темам', 'Настройки']) {
      expect(root.textContent!.toLowerCase()).not.toContain(text.toLowerCase());
    }
    expect(root.querySelectorAll('.actions a').length).toBe(4);
    expect(root.querySelector('nav [aria-current="page"]')?.textContent).toContain('Главная');
    expect(root.querySelector('main app-generation-feed')).toBeNull();
    expect(root.querySelector('app-materials-shell > .layout > app-generation-feed')).not.toBeNull();
  });

  it('does not render a history of failed generations inside the dashboard', async () => {
    TestBed.inject(BackgroundGeneration).items.set([{job:{id:'old',materialId:'material',status:'FAILED',version:3},parameters:{materialId:'material',name:'Старая ошибка генерации',questionCount:5,difficulty:'MEDIUM',questionType:'SINGLE_CHOICE',language:'ru'}}]);
    const h = await RouterTestingHarness.create('/dashboard');
    expect(h.routeNativeElement!.textContent).not.toContain('Старая ошибка генерации');
    expect(h.routeNativeElement!.querySelector('main app-generation-feed')).toBeNull();
  });

  it('opens material loading, error, retry and empty states from the main page', async () => {
    const pending = new Subject<{items: []}>();
    const api = TestBed.inject(MaterialsApi);
    vi.mocked(api.list).mockReturnValueOnce(pending);
    const h = await RouterTestingHarness.create('/dashboard');
    h.routeNativeElement!.querySelector<HTMLAnchorElement>('.actions a')!.click();
    await h.fixture.whenStable();
    expect(h.routeNativeElement!.textContent).toContain('Загрузка материалов');
    pending.error(new HttpErrorResponse({status: 500}));
    h.detectChanges();
    const root = h.routeNativeElement!;
    expect(root.querySelector('[role="alert"]')).not.toBeNull();
    root.querySelector<HTMLButtonElement>('[role="alert"] button')!.click();
    await h.fixture.whenStable();
    expect(api.list).toHaveBeenCalledTimes(2);
    expect(root.querySelector('[role="alert"]')).toBeNull();
    expect(root.textContent).toContain('Материалы не найдены');
  });

  it('clears the private shell on logout and denies the main page without a session', async () => {
    const h = await RouterTestingHarness.create('/dashboard');
    TestBed.inject(AuthService).logout();
    await h.fixture.whenStable();
    expect(TestBed.inject(Router).url).toBe('/login');
    expect(h.routeNativeElement!.querySelector('nav[aria-label="Разделы приложения"]')).toBeNull();
    vi.spyOn(TestBed.inject(AuthService), 'token', 'get').mockReturnValue(null);
    await h.navigateByUrl('/dashboard');
    expect(TestBed.inject(Router).url).toContain('/login');
  });

  it('shows real counters, seven days and an honest empty state', async () => {
    const h = await RouterTestingHarness.create('/dashboard');
    const root = h.routeNativeElement!;
    expect(Array.from(root.querySelectorAll('.stats strong')).map(n => n.textContent)).toEqual(['0','0','0','0']);
    expect(root.querySelectorAll('.days li').length).toBe(7);
    expect(root.textContent).toContain('завершённых попыток пока нет');
  });
  it('loads, reports an error without invented zeroes, and retries', async () => {
    const request = new Subject<DashboardData>();
    const api = TestBed.inject(DashboardApi);
    vi.mocked(api.summary).mockReturnValueOnce(request);
    const h = await RouterTestingHarness.create('/dashboard');
    expect(h.routeNativeElement!.textContent).toContain('Загружаем статистику');
    request.error(new Error('offline')); h.detectChanges();
    expect(h.routeNativeElement!.querySelector('.stats')).toBeNull();
    h.routeNativeElement!.querySelector<HTMLButtonElement>('[role="alert"] button')!.click();
    await h.fixture.whenStable();
    expect(api.summary).toHaveBeenCalledTimes(2);
    expect(h.routeNativeElement!.querySelector('.stats')).not.toBeNull();
  });
  it('renders actual activity and clears statistics on logout', async () => {
    vi.mocked(TestBed.inject(DashboardApi).summary).mockReturnValue(of({...emptyData,
      materialCount: 8, quizCount: 12, questionCount: 90, completedAttemptCount: 18,
      activity: emptyData.activity.map((d,i)=>({...d,completedAttempts:i===6?4:0}))}));
    const h = await RouterTestingHarness.create('/dashboard');
    expect(h.routeNativeElement!.querySelector('.stats')?.textContent).toContain('90');
    expect(h.routeNativeElement!.textContent).toContain('Завершений за неделю: 4');
    TestBed.inject(AuthService).logout(); await h.fixture.whenStable();
    expect(h.routeNativeElement!.querySelector('.stats')).toBeNull();
  });
});
