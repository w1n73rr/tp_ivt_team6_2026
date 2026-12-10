import { GenerationFeed } from '../generation/generation-feed';
import { Component, input, inject, computed, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatDialog } from '@angular/material/dialog';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { FigmaIcon } from './figma-icon';
@Component({
  selector: 'app-materials-shell',
  imports: [RouterLink, FigmaIcon, GenerationFeed],
  template: `@if (sessionVisible()) { <div class="layout">
    <aside>
      <a class="brand" routerLink="/dashboard"><app-figma-icon name="brand" /><b>ИИ-помощник</b></a>
      <nav aria-label="Разделы приложения">
        <a [class.active]="active() === 'dashboard'" [attr.aria-current]="active() === 'dashboard' ? 'page' : null" routerLink="/dashboard"><app-figma-icon name="home" />Главная</a
        ><a [class.active]="active() === 'materials'" routerLink="/materials" [attr.aria-current]="active() === 'materials' ? 'page' : null"
          ><app-figma-icon name="folder" />Мои материалы</a
        ><a [class.active]="active() === 'tests'" [attr.aria-current]="active() === 'tests' ? 'page' : null" routerLink="/tests"><app-figma-icon name="tests" />Тесты</a
        ><a routerLink="/history" [class.active]="active() === 'history'" [attr.aria-current]="active() === 'history' ? 'page' : null"><app-figma-icon name="history" />История тестов</a>
        <hr />
        <a routerLink="/profile" [class.active]="active() === 'profile'" [attr.aria-current]="active() === 'profile' ? 'page' : null"><app-figma-icon name="profile" />Профиль</a>
      </nav>
      <div class="account">
        <span class="avatar">{{ initial() }}</span>
        <div><b>{{ displayName() }}</b><small>Личный кабинет</small></div>
        <button class="logout" type="button" (click)="logout()">Выйти</button>
      </div>
    </aside>
    <main><ng-content /></main>@if (generationNotifications()) { <app-generation-feed [toast]="true" /> }
  </div> }`,
  styleUrl: './materials-shell.scss',
})
export class MaterialsShell {
  readonly generationNotifications = input(true);
  readonly active = input<'materials' | 'dashboard' | 'tests' | 'history' | 'profile'>('materials');
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  readonly sessionVisible = signal(true);
  constructor() {
    const dialogs = inject(MatDialog);
    this.auth.sessionChanges.pipe(takeUntilDestroyed()).subscribe(() => {
      this.sessionVisible.set(false);
      for (const dialog of dialogs.openDialogs) dialog.addPanelClass('session-ended-dialog');
      dialogs.closeAll();
      if (!this.auth.passwordChangePending) void this.router.navigateByUrl('/login', { replaceUrl: true });
    });
  }
  readonly displayName = computed(() => this.auth.username() || 'Пользователь');
  readonly initial = computed(() => Array.from(this.displayName())[0].toLocaleUpperCase('ru')); 
  logout(): void {
    this.auth.logout();
    void this.router.navigateByUrl('/login', { replaceUrl: true });
  }
}
