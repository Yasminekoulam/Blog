import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Button } from '../../../shared/ui/button/button';
import { Spinner } from '../../../shared/ui/spinner/spinner';
import { ArticleCard } from '../ui/article-card';
import { ArticleApi } from '../data/article.api';
import { ArticleSummaryResponse } from '../data/article.model';
import { Page } from '../../../core/models/page.model';

@Component({
  selector: 'app-my-articles-page',
  standalone: true,
  imports: [RouterLink, ArticleCard, Button, Spinner],
  templateUrl: './my-articles.page.html',
})
export class MyArticlesPage {
  private readonly articleApi = inject(ArticleApi);

  protected readonly page = signal<Page<ArticleSummaryResponse> | null>(null);
  protected readonly loading = signal(true);

  constructor() {
    this.articleApi.listMine().subscribe({
      next: (page) => {
        this.page.set(page);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }
}
