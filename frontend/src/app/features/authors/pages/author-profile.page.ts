import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { Page } from '../../../core/models/page.model';
import { Avatar } from '../../../shared/ui/avatar/avatar';
import { Spinner } from '../../../shared/ui/spinner/spinner';
import { ArticleSummaryResponse } from '../../articles/data/article.model';
import { ArticleCard } from '../../articles/ui/article-card';
import { AuthorApi } from '../data/author.api';
import { AuthorProfileResponse } from '../data/author.model';

@Component({
  selector: 'app-author-profile-page',
  standalone: true,
  imports: [Avatar, Spinner, ArticleCard],
  templateUrl: './author-profile.page.html',
})
export class AuthorProfilePage {
  private readonly route = inject(ActivatedRoute);
  private readonly authorApi = inject(AuthorApi);

  protected readonly profile = signal<AuthorProfileResponse | null>(null);
  protected readonly articles = signal<Page<ArticleSummaryResponse> | null>(null);
  protected readonly loading = signal(true);
  protected readonly notFound = signal(false);

  constructor() {
    const username = this.route.snapshot.paramMap.get('username')!;
    this.authorApi.getProfile(username).subscribe({
      next: (profile) => {
        this.profile.set(profile);
        this.loading.set(false);
      },
      error: () => {
        this.notFound.set(true);
        this.loading.set(false);
      },
    });
    this.authorApi.listArticles(username).subscribe((articles) => this.articles.set(articles));
  }
}
