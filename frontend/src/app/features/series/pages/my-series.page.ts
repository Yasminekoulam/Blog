import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthStore } from '../../auth/data/auth.store';
import { Button } from '../../../shared/ui/button/button';
import { Card } from '../../../shared/ui/card/card';
import { Spinner } from '../../../shared/ui/spinner/spinner';
import { SeriesApi } from '../data/series.api';
import { SeriesResponse } from '../data/series.model';

@Component({
  selector: 'app-my-series-page',
  standalone: true,
  imports: [FormsModule, RouterLink, Button, Card, Spinner],
  templateUrl: './my-series.page.html',
})
export class MySeriesPage {
  private readonly seriesApi = inject(SeriesApi);
  protected readonly authStore = inject(AuthStore);

  protected readonly series = signal<SeriesResponse[]>([]);
  protected readonly loading = signal(true);
  protected readonly creating = signal(false);

  protected newTitle = '';
  protected newDescription = '';

  protected readonly editingId = signal<number | null>(null);
  protected editTitle = '';
  protected editDescription = '';

  constructor() {
    this.seriesApi.listMine().subscribe({
      next: (page) => {
        this.series.set(page.content);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  protected create(): void {
    const title = this.newTitle.trim();
    if (!title) return;

    this.creating.set(true);
    this.seriesApi.create({ title, description: this.newDescription.trim() || undefined }).subscribe({
      next: (created) => {
        this.series.update((list) => [created, ...list]);
        this.newTitle = '';
        this.newDescription = '';
        this.creating.set(false);
      },
      error: () => this.creating.set(false),
    });
  }

  protected startEdit(entry: SeriesResponse): void {
    this.editingId.set(entry.id);
    this.editTitle = entry.title;
    this.editDescription = entry.description ?? '';
  }

  protected cancelEdit(): void {
    this.editingId.set(null);
  }

  protected saveEdit(id: number): void {
    const title = this.editTitle.trim();
    if (!title) return;

    this.seriesApi.update(id, { title, description: this.editDescription.trim() || undefined }).subscribe({
      next: (updated) => {
        this.series.update((list) => list.map((s) => (s.id === id ? updated : s)));
        this.editingId.set(null);
      },
    });
  }

  protected remove(id: number): void {
    if (!confirm('Delete this series? Its articles will remain, simply ungrouped.')) return;
    this.seriesApi.delete(id).subscribe({
      next: () => this.series.update((list) => list.filter((s) => s.id !== id)),
    });
  }
}
