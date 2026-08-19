import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Badge } from '../../../shared/ui/badge/badge';
import { Card } from '../../../shared/ui/card/card';
import { ArticleSummaryResponse } from '../data/article.model';

@Component({
  selector: 'app-article-card',
  standalone: true,
  imports: [RouterLink, Card, Badge],
  templateUrl: './article-card.html',
})
export class ArticleCard {
  readonly article = input.required<ArticleSummaryResponse>();
  /** Show the DRAFT/PRIVATE/TRASHED status badge — used on "My Writing", not the public explore grid. */
  readonly showStatus = input(false);

  protected readonly publishedLabel = computed(() => {
    const date = this.article().publishedAt ?? this.article().createdAt;
    return new Date(date).toLocaleDateString(undefined, { year: 'numeric', month: 'long', day: 'numeric' });
  });
}
