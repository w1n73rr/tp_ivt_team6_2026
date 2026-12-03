import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { ProfilePage } from './profile';
import { AuthService } from '../../core/auth/auth.service';

describe('Profile', () => {
  beforeEach(() => TestBed.configureTestingModule({
    providers: [provideRouter([{ path: 'login', children: [] }]), provideHttpClient(), provideHttpClientTesting()],
  }));
  function open() {
    const page = TestBed.createComponent(ProfilePage).componentInstance;
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/users/me').flush({ username: 'student' });
    page.form.setValue({ currentPassword: ' old pass ', password: ' new pass ', confirmPassword: ' new pass ' });
    return { page, http };
  }
  it('blocks mismatch and duplicate submit, sends exact values and logs out after 204', () => {
    const { page, http } = open();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    page.form.controls.confirmPassword.setValue('different');
    page.submit();
    http.expectNone('/api/users/me/password');
    page.form.controls.confirmPassword.setValue(' new pass ');
    page.submit();
    page.submit();
    const request = http.expectOne('/api/users/me/password');
    expect(request.request.body).toEqual({ currentPassword: ' old pass ', newPassword: ' new pass ' });
    request.flush(null, { status: 204, statusText: 'No Content' });
    expect(page.form.controls.password.value).toBe('');
    expect(page.username()).toBe('');
    expect(navigate).toHaveBeenCalledWith('/login');
    http.verify();
  });
  it.each(['CURRENT_PASSWORD_INVALID', 'PASSWORD_POLICY_VIOLATION', 'PASSWORD_UNCHANGED'])('handles %s at the field', code => {
    const { page, http } = open();
    page.submit();
    http.expectOne('/api/users/me/password').flush({ code }, { status: 400, statusText: 'Bad Request' });
    expect(code === 'CURRENT_PASSWORD_INVALID' ? page.currentError() : page.newError()).not.toBe('');
    expect(page.state()).toBe('ready');
    http.verify();
  });
  it('clears passwords and requires manual login for an unknown outcome without retry', () => {
    const { page, http } = open();
    page.submit();
    http.expectOne('/api/users/me/password').error(new ProgressEvent('error'));
    expect(page.state()).toBe('unknown');
    expect(page.form.controls.password.value).toBe('');
    page.submit();
    http.expectNone('/api/users/me/password');
    http.verify();
  });
  it('clears profile data on session expiry', () => {
    const { page, http } = open();
    TestBed.inject(AuthService).logout();
    expect(page.username()).toBe('');
    expect(page.form.controls.currentPassword.value).toBe('');
    http.verify();
  });
  it('saves display name and requires login after username change', () => {
    const { page, http } = open();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    page.names.setValue({ username: 'student', displayName: 'Имя' });
    page.saveNames();
    page.saveNames();
    const request = http.expectOne('/api/users/me');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ username: 'student', displayName: 'Имя' });
    request.flush({ username: 'student', displayName: 'Имя' });
    expect(page.nameMessage()).toBe('Изменения сохранены.');
    page.names.controls.username.setValue('new-login');
    page.saveNames();
    http.expectOne('/api/users/me').flush({ username: 'new-login', displayName: 'Имя' });
    expect(navigate).toHaveBeenCalledWith('/login');
    http.verify();
  });});
