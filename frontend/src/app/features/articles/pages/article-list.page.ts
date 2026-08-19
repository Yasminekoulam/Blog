import { Component, computed, inject, signal } from '@angular/core';
import { Page } from '../../../core/models/page.model';
import { Button } from '../../../shared/ui/button/button';
import { Spinner } from '../../../shared/ui/spinner/spinner';
import { ArticleCard } from '../ui/article-card';
import { ArticleApi } from '../data/article.api';
import { ArticleSummaryResponse } from '../data/article.model';

@Component({
  selector: 'app-article-list-page',
  standalone: true,
  imports: [ArticleCard, Button, Spinner],
  templateUrl: './article-list.page.html',
})
export class ArticleListPage {
  private readonly articleApi = inject(ArticleApi);

  protected readonly page = signal<Page<ArticleSummaryResponse> | null>(null);
  protected readonly loading = signal(true);
  protected readonly pageNumber = signal(0);
  protected readonly totalPages = computed(() => Math.max(this.page()?.page.totalPages ?? 1, 1));

  constructor() {
    this.load();
  }

  private load(): void {
    this.loading.set(true);
    this.articleApi.listPublished(this.pageNumber()).subscribe({
      next: (page) => {
        this.page.set(page);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  protected next(): void {
    this.pageNumber.update((n) => n + 1);
    this.load();
  }

  protected previous(): void {
    this.pageNumber.update((n) => Math.max(0, n - 1));
    this.load();
  }
}
