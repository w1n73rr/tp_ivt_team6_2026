import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { ProfilePage } from './profile';
import { AuthService } from '../../core/auth/auth.service';
import { sessionInterceptor } from '../../core/auth/session-interceptor';

describe('Password outcome and the real session boundary (#193)', () => {
  beforeEach(() => {
    vi.useFakeTimers();sessionStorage.clear();
    sessionStorage.setItem('exam-ai-session',JSON.stringify({token:'synthetic-token',username:'student'}));
    TestBed.configureTestingModule({providers:[provideRouter([]),provideHttpClient(withInterceptors([sessionInterceptor])),provideHttpClientTesting()]});
  });
  afterEach(() => {TestBed.resetTestingModule();vi.useRealTimers();sessionStorage.clear();});
  function open() {
    const fixture=TestBed.createComponent(ProfilePage),http=TestBed.inject(HttpTestingController);
    const navigate=vi.spyOn(TestBed.inject(Router),'navigateByUrl').mockResolvedValue(true);
    http.expectOne('/api/users/me').flush({username:'student'});fixture.detectChanges();
    vi.advanceTimersByTime(1);http.expectOne('/api/generation-jobs').flush({items:[]});
    fixture.componentInstance.form.setValue({currentPassword:'old pass',password:'new pass',confirmPassword:'new pass'});
    return {fixture,http,navigate,page:fixture.componentInstance,auth:TestBed.inject(AuthService)};
  }
  it.each(['lost-response','invalid-success-body'])('keeps only the public notice after %s and stops polling without repeating PUT', kind => {
    const {fixture,http,navigate,page,auth}=open();page.submit();
    const put=http.expectOne('/api/users/me/password');
    if(kind==='lost-response')put.error(new ProgressEvent('error'));
    else put.flush('incomplete',{status:200,statusText:'OK'});
    fixture.detectChanges();vi.advanceTimersByTime(12000);fixture.detectChanges();
    expect(page.state()).toBe('unknown');expect(auth.token).toBeNull();
    expect(fixture.nativeElement.textContent).toContain('Не удалось подтвердить смену пароля.');
    expect(fixture.nativeElement.querySelector('app-materials-shell')).toBeNull();
    expect(fixture.nativeElement.querySelector('input')).toBeNull();
    expect(navigate).not.toHaveBeenCalled();http.expectNone('/api/generation-jobs');
    page.submit();http.expectNone('/api/users/me/password');
    fixture.nativeElement.querySelector('button').click();
    expect(navigate).toHaveBeenCalledWith('/login');http.verify();
  });
  it('preserves the unknown notice when a background 401 revokes a session during the PUT', () => {
    const {fixture,http,navigate,page}=open();page.submit();const put=http.expectOne('/api/users/me/password');
    vi.advanceTimersByTime(4000);http.expectOne('/api/generation-jobs').flush({}, {status:401,statusText:'Unauthorized'});
    fixture.detectChanges();expect(put.cancelled).toBe(true);expect(page.state()).toBe('unknown');
    expect(navigate).not.toHaveBeenCalled();expect(fixture.nativeElement.querySelector('button')?.textContent).toContain('Перейти ко входу');
    http.verify();
  });
  it('still redirects on a confirmed password request 401', () => {
    const {fixture,http,navigate,page}=open();page.submit();
    http.expectOne('/api/users/me/password').flush({}, {status:401,statusText:'Unauthorized'});fixture.detectChanges();
    expect(navigate).toHaveBeenCalled();expect(TestBed.inject(AuthService).passwordChangePending).toBe(false);http.verify();
  });
  it.each(['CURRENT_PASSWORD_INVALID','PASSWORD_POLICY_VIOLATION','PASSWORD_UNCHANGED'])('does not hold navigation or clear the session after confirmed 400 %s', code => {
    const {fixture,http,navigate,page,auth}=open();page.submit();
    http.expectOne('/api/users/me/password').flush({code},{status:400,statusText:'Bad Request'});fixture.detectChanges();
    expect(page.state()).toBe('ready');expect(auth.token).not.toBeNull();expect(auth.passwordChangePending).toBe(false);
    expect(navigate).not.toHaveBeenCalled();
    auth.logout();expect(navigate).toHaveBeenCalled();http.verify();
  });
});
