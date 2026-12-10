import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { HistoryPageComponent } from './history';

describe('History page', () => {
  beforeEach(() => TestBed.configureTestingModule({
    providers: [provideRouter([{ path: 'login', children: [] }]), provideHttpClient(), provideHttpClientTesting()],
  }));
  it('keeps repeated attempts distinct and links deleted tests by attempt ID', () => {
    const fixture = TestBed.createComponent(HistoryPageComponent);
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/attempts?page=0&size=20').flush({
      items: ['a', 'b'].map(id => ({
        id, quiz: { name: '<img src=x>', materialName: 'Лекция', questionCount: 5 },
        score: 2.5, scorePercent: 50, completedAt: '2026-12-01T10:00:00Z', quizAvailable: false,
      })), page: 0, size: 20, totalElements: 2,
    });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('tbody tr')).toHaveLength(2);
    expect(fixture.nativeElement.querySelector('img')).toBeNull();
    expect(fixture.nativeElement.querySelector('.score').textContent).toContain('50,0%');
    expect(fixture.nativeElement.querySelector('td small').textContent).toContain('2,50 / 5');
    expect([...fixture.nativeElement.querySelectorAll('.result-link')].map((link: unknown) =>
      (link as HTMLAnchorElement).getAttribute('href'))).toEqual(['/attempts/a/result?from=history&sourceUnavailable=1', '/attempts/b/result?from=history&sourceUnavailable=1']);
    TestBed.inject(AuthService).logout();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('tbody')).toBeNull();
    http.verify();
  });
  it('retries failures and displays an empty list', () => {
    const fixture = TestBed.createComponent(HistoryPageComponent);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Загружаем');
    http.expectOne('/api/attempts?page=0&size=20').flush({}, { status: 503, statusText: 'Unavailable' });
    expect(fixture.componentInstance.state().kind).toBe('error');
    fixture.componentInstance.openPage(0);
    http.expectOne('/api/attempts?page=0&size=20').flush({ items: [], page: 0, size: 20, totalElements: 0 });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('История пока пуста');
    http.verify();
  });
});
