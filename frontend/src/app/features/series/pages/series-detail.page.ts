import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { Spinner } from '../../../shared/ui/spinner/spinner';
import { ArticleSummaryResponse } from '../../articles/data/article.model';
import { AuthorApi } from '../../authors/data/author.api';
import { SeriesResponse } from '../data/series.model';
import { SeriesChapterList } from '../ui/series-chapter-list';

@Component({
  selector: 'app-series-detail-page',
  standalone: true,
  imports: [Spinner, SeriesChapterList],
  templateUrl: './series-detail.page.html',
})
export class SeriesDetailPage {
  private readonly route = inject(ActivatedRoute);
  private readonly authorApi = inject(AuthorApi);

  protected readonly series = signal<SeriesResponse | null>(null);
  protected readonly chapters = signal<ArticleSummaryResponse[]>([]);
  protected readonly loading = signal(true);
  protected readonly notFound = signal(false);

  constructor() {
    const username = this.route.snapshot.paramMap.get('username')!;
    const seriesId = Number(this.route.snapshot.paramMap.get('id'));

    this.authorApi.listSeries(username).subscribe({
      next: (page) => {
        const match = page.content.find((s) => s.id === seriesId) ?? null;
        this.series.set(match);
        this.notFound.set(!match);
        this.loading.set(false);
      },
      error: () => {
        this.notFound.set(true);
        this.loading.set(false);
      },
    });

    this.authorApi.listArticles(username, 0, 100).subscribe((page) => {
      this.chapters.set(
        page.content
          .filter((article) => article.seriesId === seriesId)
          .sort((a, b) => new Date(a.publishedAt ?? a.createdAt).getTime() - new Date(b.publishedAt ?? b.createdAt).getTime()),
      );
    });
  }
}
