import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
export interface DashboardData {
  materialCount: number; quizCount: number; questionCount: number; completedAttemptCount: number;
  timezone: string; activity: {date: string; completedAttempts: number}[];
}
@Injectable({providedIn: 'root'})
export class DashboardApi {
  private readonly http = inject(HttpClient);
  summary() { return this.http.get<DashboardData>('/api/dashboard', {
    params: {timezone: Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'},
  }); }
}
