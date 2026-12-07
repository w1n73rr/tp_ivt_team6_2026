import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { AuthService } from '../../core/auth/auth.service';
import { BackgroundGeneration, BackgroundJob } from './background-generation';

const item: BackgroundJob = {job: {id:'job', materialId:'material',status:'RUNNING',version:2,stage:'GENERATING'}, parameters:{materialId:'material',name:'<script>Тест</script>',questionCount:5,difficulty:'MEDIUM',questionType:'SINGLE_CHOICE',language:'ru'}};
describe('Background generation recovery', () => {
  let auth: AuthService; let http: HttpTestingController;
  beforeEach(() => {
    vi.useFakeTimers(); sessionStorage.clear();
    sessionStorage.setItem('exam-ai-session', JSON.stringify({token:'test-token',username:'student'}));
    TestBed.configureTestingModule({providers:[provideHttpClient(),provideHttpClientTesting()]});
    auth=TestBed.inject(AuthService); http=TestBed.inject(HttpTestingController);
  });
  afterEach(() => { TestBed.resetTestingModule(); vi.useRealTimers(); sessionStorage.clear(); });
  function fetch() { vi.advanceTimersByTime(1); return http.expectOne('/api/generation-jobs'); }
  it('recovers real jobs without a local snapshot and uses authorization', () => {
    const feed=TestBed.inject(BackgroundGeneration); const req=fetch();
    expect(req.request.headers.get('Authorization')).toBe('Bearer test-token');
    req.flush({items:[item]}); expect(feed.items()[0].job.stage).toBe('GENERATING');
  });
  it('does not replace a newer snapshot with an older one', () => {
    const feed=TestBed.inject(BackgroundGeneration); fetch().flush({items:[item]});
    vi.advanceTimersByTime(4000); http.expectOne('/api/generation-jobs').flush({items:[{...item,job:{...item.job,version:1,stage:'PREPARING'}}]});
    expect(feed.items()[0].job.version).toBe(2);
  });
  it('a temporary status error does not turn a running job into failure', () => {
    const feed=TestBed.inject(BackgroundGeneration); fetch().flush({items:[item]});
    vi.advanceTimersByTime(4000); http.expectOne('/api/generation-jobs').flush({}, {status:503,statusText:'Unavailable'});
    expect(feed.items()[0].job.status).toBe('RUNNING'); expect(feed.error()).toContain('может продолжаться');
    vi.advanceTimersByTime(4000); http.expectOne('/api/generation-jobs').flush({items:[{...item,job:{...item.job,status:'FAILED',version:3,error:{code:'MODEL_TIMEOUT'}}}]});
    expect(feed.items()[0].job.status).toBe('FAILED'); expect(feed.error()).toBe('');
  });
  it('clears private jobs immediately and cancels in-flight reads on logout', () => {
    const feed=TestBed.inject(BackgroundGeneration); fetch().flush({items:[item]});
    vi.advanceTimersByTime(4000); const req=http.expectOne('/api/generation-jobs');
    auth.logout(); expect(req.cancelled).toBe(true); expect(feed.items()).toEqual([]);
  });
  it('starts no request without a session', () => {
    auth.logout(); TestBed.inject(BackgroundGeneration); vi.advanceTimersByTime(8000);
    http.expectNone('/api/generation-jobs');
  });
  it('keeps restored failures on the dashboard without replaying old notifications', () => {
    const feed=TestBed.inject(BackgroundGeneration);fetch().flush({items:[{...item,job:{...item.job,status:'FAILED'}}]});
    expect(feed.items().length).toBe(1);expect(feed.notifications()).toEqual([]);
  });
  it('notifies when the active generation reaches a terminal status', () => {
    const feed=TestBed.inject(BackgroundGeneration);fetch().flush({items:[item]});
    feed.dismiss('job');
    vi.advanceTimersByTime(4000);http.expectOne('/api/generation-jobs').flush({items:[{...item,job:{...item.job,status:'COMPLETED',version:3,quizId:'saved'}}]});
    expect(feed.notifications()).toContain('job');expect(feed.dismissed()).not.toContain('job');
    feed.dismiss('job');expect(feed.dismissed()).toContain('job');
  });
  it('handles a malformed API snapshot without losing the last confirmed state', () => {
    const feed=TestBed.inject(BackgroundGeneration); fetch().flush({items:[item]});
    vi.advanceTimersByTime(4000); http.expectOne('/api/generation-jobs').flush({items:null});
    expect(feed.items()[0].job.status).toBe('RUNNING'); expect(feed.error()).not.toBe('');
  });
});
