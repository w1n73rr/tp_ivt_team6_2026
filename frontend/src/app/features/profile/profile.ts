import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { finalize, Subject, switchMap, startWith, takeUntil, catchError, of } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { passwordsMatch } from '../auth/register/register';
import { MaterialsShell } from '../materials/materials-shell';

@Component({
  imports: [MaterialsShell, ReactiveFormsModule],
  templateUrl: './profile.html',
  styleUrl: './profile.scss',
})
export class ProfilePage {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly load = new Subject<void>();
  readonly nameSaving = signal(false);
  readonly nameMessage = signal('');
  readonly names = inject(FormBuilder).nonNullable.group({
    username: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(50), Validators.pattern(/\S/)]],
    displayName: ['', [Validators.required, Validators.maxLength(100), Validators.pattern(/\S/)]],
  });
  readonly username = signal('');
  readonly state = signal<'loading' | 'ready' | 'error' | 'unknown' | 'auth'>('loading');
  readonly sending = signal(false);
  readonly currentError = signal('');
  readonly newError = signal('');
  readonly form = inject(FormBuilder).nonNullable.group({
    currentPassword: ['', Validators.required],
    password: ['', [Validators.required, Validators.minLength(6), Validators.maxLength(100)]],
    confirmPassword: ['', Validators.required],
  }, { validators: passwordsMatch });

  constructor() {
    this.destroyRef.onDestroy(() => { this.auth.passwordChangePending = false; });
    this.auth.sessionChanges.pipe(takeUntilDestroyed()).subscribe(() => {
      this.form.reset();
      this.names.reset();
      this.username.set('');
      this.state.set(this.auth.passwordChangePending ? 'unknown' : 'auth');
    });
    this.load.pipe(
      startWith(undefined),
      switchMap(() => {
        this.state.set('loading');
        return this.http.get<{ username: string; displayName?: string }>('/api/users/me').pipe(
          catchError((error: HttpErrorResponse) => {
            this.state.set(error.status === 401 ? 'auth' : 'error');
            return of(null);
          }),
        );
      }),
      takeUntil(this.auth.sessionChanges),
      takeUntilDestroyed(),
    ).subscribe(profile => {
      if (profile) {
        this.username.set(profile.username);
        this.names.setValue({ username: profile.username, displayName: profile.displayName ?? profile.username });
        this.state.set('ready');
      }
    });
  }

  saveNames(): void {
    if (this.nameSaving() || this.sending() || this.state() !== 'ready') return;
    this.names.markAllAsTouched();
    if (this.names.invalid) return;
    this.nameMessage.set('');
    const values = this.names.getRawValue();
    const loginChanged = values.username !== this.username();
    this.nameSaving.set(true);
    this.http.patch<{ username: string; displayName: string }>('/api/users/me', values).pipe(
      takeUntil(this.auth.sessionChanges),
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.nameSaving.set(false)),
    ).subscribe({
      next: profile => {
        if (loginChanged) { this.login(); return; }
        this.names.setValue({ username: profile.username, displayName: profile.displayName });
        this.nameMessage.set('Изменения сохранены.');
      },
      error: (error: HttpErrorResponse) => {
        if (error.status === 401) { this.login(); return; }
        this.nameMessage.set(error.status === 409 ? 'Этот логин уже занят.' : 'Не удалось сохранить данные. Обновите профиль перед повтором.');
      },
    });
  }

  reload(): void { this.load.next(); }

  login(): void {
    this.auth.passwordChangePending = false;
    this.form.reset();
    this.auth.logout();
    void this.router.navigateByUrl('/login');
  }

  submit(): void {
    if (this.sending() || this.nameSaving() || this.state() !== 'ready') return;
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.currentError.set('');
    this.newError.set('');
    const { currentPassword, password } = this.form.getRawValue();
    this.sending.set(true);
    this.auth.passwordChangePending = true;
    this.http.put('/api/users/me/password', { currentPassword, newPassword: password }, { observe: 'response' }).pipe(
      takeUntil(this.auth.sessionChanges),
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.sending.set(false)),
    ).subscribe({
      next: response => {
        if (response.status === 204) this.login();
        else this.unknown();
      },
      error: (error: HttpErrorResponse) => {
        if (error.status === 401) { this.login(); return; }
        if (error.status === 400) {
          this.auth.passwordChangePending = false;
          switch (error.error?.code) {
            case 'CURRENT_PASSWORD_INVALID': this.currentError.set('Текущий пароль неверен.'); return;
            case 'PASSWORD_POLICY_VIOLATION': this.newError.set('Пароль должен содержать от 6 до 100 символов.'); return;
            case 'PASSWORD_UNCHANGED': this.newError.set('Новый пароль должен отличаться от текущего.'); return;
          }
        }
        this.unknown();
      },
    });
  }

  private unknown(): void {
    this.auth.passwordChangePending = true;
    this.form.reset();
    this.names.reset();
    this.username.set('');
    this.state.set('unknown');
    this.auth.logout();
  }
}
