import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ArticleSummaryResponse } from '../../articles/data/article.model';

@Component({
  selector: 'app-series-chapter-list',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './series-chapter-list.html',
})
export class SeriesChapterList {
  readonly chapters = input.required<ArticleSummaryResponse[]>();
}
