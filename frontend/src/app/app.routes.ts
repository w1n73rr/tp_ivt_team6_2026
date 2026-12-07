import { GenerationJobPage } from './features/generation/generation-job-page';
import { MaterialUpload } from './features/materials/upload/upload';
import { Materials } from './features/materials/materials';
import { Routes } from '@angular/router';

import { Login } from './features/auth/login/login';
import { Register } from './features/auth/register/register';
import { Dashboard } from './features/dashboard/dashboard';
import { NotFound } from './not-found/not-found';
import { Generation } from './features/generation/generation';
import { TestsPage } from './features/tests/tests';
import { testsAccess } from './core/auth/tests-access';

import { AttemptPage } from './features/attempt/attempt';

import { AttemptResultPage } from './features/attempt/attempt-result';

import { HistoryPageComponent } from './features/history/history';

import { ProfilePage } from './features/profile/profile';

export const routes: Routes = [
  { path: 'generation-jobs/:jobId', component: GenerationJobPage, canActivate: [testsAccess] },
  {
    path: '',
    redirectTo: 'login',
    pathMatch: 'full',
  },
  {
    path: 'login',
    component: Login,
  },
  {
    path: 'register',
    component: Register,
  },
  {
    path: 'dashboard',
    component: Dashboard,
    canActivate: [testsAccess],
  },
  { path: 'materials/upload', component: MaterialUpload, canActivate: [testsAccess] },
  { path: 'materials/:materialId/generate', component: Generation, canActivate: [testsAccess] },
  { path: 'materials', component: Materials, canActivate: [testsAccess] },
  { path: 'attempts/:attemptId/result', component: AttemptResultPage, canActivate: [testsAccess] },
  { path: 'attempts/:attemptId', component: AttemptPage, canActivate: [testsAccess] },
  { path: 'profile', component: ProfilePage, canActivate: [testsAccess] },
  { path: 'history', component: HistoryPageComponent, canActivate: [testsAccess] },
  { path: 'tests', component: TestsPage, canActivate: [testsAccess] },
  {
    path: '**',
    component: NotFound,
  },
];
