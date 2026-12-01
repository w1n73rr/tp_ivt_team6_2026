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

describe('Dashboard MVP', () => {
  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(),
      { provide: TESTS_SOURCE, useValue: { demo: true, list: () => of({ items: [] }) } }] });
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

  it('shows only supported actions, the common menu and the future status slot', async () => {
    const h = await RouterTestingHarness.create();
    await h.navigateByUrl('/dashboard', Dashboard);
    const root = h.routeNativeElement!;
    for (const text of ['Уведомления', 'тренировк', 'успеваемость', 'Пройдено тестов',
      'Изучено вопросов', 'Статистика пока недоступна', 'слабым темам', 'Настройки']) {
      expect(root.textContent!.toLowerCase()).not.toContain(text.toLowerCase());
    }
    expect(root.querySelectorAll('.actions a').length).toBe(4);
    expect(root.querySelector('nav [aria-current="page"]')?.textContent).toContain('Главная');
    expect(root.querySelector('.generation-status-slot')).not.toBeNull();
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
});
