import { Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Page } from '../../../core/models/page.model';
import { Avatar } from '../../../shared/ui/avatar/avatar';
import { Card } from '../../../shared/ui/card/card';
import { Spinner } from '../../../shared/ui/spinner/spinner';
import { ArticleSummaryResponse } from '../../articles/data/article.model';
import { ArticleCard } from '../../articles/ui/article-card';
import { AuthStore } from '../../auth/data/auth.store';
import { BecomeAuthorCard } from '../../author-requests/ui/become-author-card';
import { SeriesResponse } from '../../series/data/series.model';
import { AuthorApi } from '../data/author.api';
import { AuthorProfileResponse } from '../data/author.model';

@Component({
  selector: 'app-author-profile-page',
  standalone: true,
  imports: [RouterLink, Avatar, Card, Spinner, ArticleCard, BecomeAuthorCard],
  templateUrl: './author-profile.page.html',
})
export class AuthorProfilePage {
  private readonly route = inject(ActivatedRoute);
  private readonly authorApi = inject(AuthorApi);
  protected readonly authStore = inject(AuthStore);

  protected readonly username = this.route.snapshot.paramMap.get('username')!;
  protected readonly profile = signal<AuthorProfileResponse | null>(null);
  protected readonly articles = signal<Page<ArticleSummaryResponse> | null>(null);
  protected readonly series = signal<SeriesResponse[]>([]);
  protected readonly loading = signal(true);
  protected readonly notFound = signal(false);

  protected readonly isOwnProfile = computed(() => this.authStore.username() === this.username);
  protected readonly canApplyToWrite = computed(() => this.isOwnProfile() && this.authStore.role() === 'READER');

  constructor() {
    this.authorApi.getProfile(this.username).subscribe({
      next: (profile) => {
        this.profile.set(profile);
        this.loading.set(false);
      },
      error: () => {
        this.notFound.set(true);
        this.loading.set(false);
      },
    });
    this.authorApi.listArticles(this.username).subscribe((articles) => this.articles.set(articles));
    this.authorApi.listSeries(this.username).subscribe((page) => this.series.set(page.content));
  }
}
