import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AppError } from '../../../core/models/app-error.model';
import { Button } from '../../../shared/ui/button/button';
import { Card } from '../../../shared/ui/card/card';
import { AuthorRequestApi } from '../data/author-request.api';

@Component({
  selector: 'app-become-author-card',
  standalone: true,
  imports: [FormsModule, Button, Card],
  templateUrl: './become-author-card.html',
})
export class BecomeAuthorCard {
  private readonly api = inject(AuthorRequestApi);

  protected readonly expanded = signal(false);
  protected readonly submitting = signal(false);
  protected readonly submitted = signal(false);
  protected readonly error = signal<string | null>(null);

  protected motivation = '';

  protected expand(): void {
    this.expanded.set(true);
  }

  protected submit(): void {
    const motivation = this.motivation.trim();
    if (!motivation) return;

    this.submitting.set(true);
    this.error.set(null);
    this.api.submit({ motivation }).subscribe({
      next: () => {
        this.submitting.set(false);
        this.submitted.set(true);
      },
      error: (err: AppError) => {
        this.submitting.set(false);
        this.error.set(err.detail || 'Something went wrong. Please try again.');
      },
    });
  }
}
