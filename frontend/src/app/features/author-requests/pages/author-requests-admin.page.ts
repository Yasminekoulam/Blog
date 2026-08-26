import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { AppError } from '../../../core/models/app-error.model';
import { Card } from '../../../shared/ui/card/card';
import { Button } from '../../../shared/ui/button/button';
import { Spinner } from '../../../shared/ui/spinner/spinner';
import { AuthorRequestApi } from '../data/author-request.api';
import { AuthorRequestResponse } from '../data/author-request.model';

@Component({
  selector: 'app-author-requests-admin-page',
  standalone: true,
  imports: [DatePipe, Card, Button, Spinner],
  templateUrl: './author-requests-admin.page.html',
})
export class AuthorRequestsAdminPage {
  private readonly api = inject(AuthorRequestApi);

  protected readonly requests = signal<AuthorRequestResponse[]>([]);
  protected readonly loading = signal(true);
  protected readonly loadError = signal<string | null>(null);
  protected readonly actioningId = signal<number | null>(null);
  protected readonly actionError = signal<string | null>(null);

  constructor() {
    this.load();
  }

  private load(): void {
    this.loading.set(true);
    this.loadError.set(null);
    this.api.listPending().subscribe({
      next: (requests) => {
        this.requests.set(requests);
        this.loading.set(false);
      },
      error: (err: AppError) => {
        this.loadError.set(err.detail || 'Pending requests could not be loaded.');
        this.loading.set(false);
      },
    });
  }

  protected approve(id: number): void {
    this.runAction(id, this.api.approve(id));
  }

  protected reject(id: number): void {
    this.runAction(id, this.api.reject(id));
  }

  private runAction(id: number, action: ReturnType<AuthorRequestApi['approve']>): void {
    this.actioningId.set(id);
    this.actionError.set(null);
    action.subscribe({
      next: () => {
        this.requests.update((list) => list.filter((r) => r.id !== id));
        this.actioningId.set(null);
      },
      error: (err: AppError) => {
        this.actionError.set(err.detail || 'That action could not be completed.');
        this.actioningId.set(null);
      },
    });
  }
}
