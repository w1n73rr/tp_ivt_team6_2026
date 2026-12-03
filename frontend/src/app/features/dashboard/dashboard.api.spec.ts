import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { DashboardApi } from './dashboard.api';
describe('Dashboard API', () => {
  it('uses the browser timezone, no owner from the client, and preserves real counters', () => {
    TestBed.configureTestingModule({providers:[provideHttpClient(), provideHttpClientTesting()]});
    const api=TestBed.inject(DashboardApi);const http=TestBed.inject(HttpTestingController);
    let actual: unknown;api.summary().subscribe(data=>actual=data);
    const request=http.expectOne(r=>r.url==='/api/dashboard');
    expect(request.request.params.keys()).toEqual(['timezone']);
    expect(request.request.params.get('timezone')).toBe(Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC');
    const data={materialCount:2,quizCount:3,questionCount:15,completedAttemptCount:4,timezone:'UTC',activity:[]};
    request.flush(data);expect(actual).toEqual(data);http.verify();
  });
});
