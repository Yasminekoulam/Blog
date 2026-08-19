import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API_BASE_URL } from '../../../core/config/api.config';
import { Page } from '../../../core/models/page.model';
import { ArticleSummaryResponse } from '../../articles/data/article.model';
import { SeriesResponse } from '../../series/data/series.model';
import { AuthorProfileResponse } from './author.model';

@Injectable({ providedIn: 'root' })
export class AuthorApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  getProfile(username: string) {
    return this.http.get<AuthorProfileResponse>(`${this.baseUrl}/authors/${username}`);
  }

  listArticles(username: string, page = 0, size = 12) {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<Page<ArticleSummaryResponse>>(`${this.baseUrl}/authors/${username}/articles`, { params });
  }

  listSeries(username: string, page = 0, size = 20) {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<Page<SeriesResponse>>(`${this.baseUrl}/authors/${username}/series`, { params });
  }
}
