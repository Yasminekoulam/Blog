import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API_BASE_URL } from '../../../core/config/api.config';
import { Page } from '../../../core/models/page.model';
import { ArticleCreateRequest, ArticleResponse, ArticleSummaryResponse, ArticleUpdateRequest } from './article.model';

@Injectable({ providedIn: 'root' })
export class ArticleApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  listPublished(page = 0, size = 12) {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<Page<ArticleSummaryResponse>>(`${this.baseUrl}/articles`, { params });
  }

  listMine(page = 0, size = 12) {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<Page<ArticleSummaryResponse>>(`${this.baseUrl}/articles/mine`, { params });
  }

  getById(id: number) {
    return this.http.get<ArticleResponse>(`${this.baseUrl}/articles/${id}`);
  }

  create(request: ArticleCreateRequest) {
    return this.http.post<ArticleResponse>(`${this.baseUrl}/articles`, request);
  }

  update(id: number, request: ArticleUpdateRequest) {
    return this.http.patch<ArticleResponse>(`${this.baseUrl}/articles/${id}`, request);
  }

  publish(id: number) {
    return this.http.post<ArticleResponse>(`${this.baseUrl}/articles/${id}/publish`, {});
  }

  makePrivate(id: number) {
    return this.http.post<ArticleResponse>(`${this.baseUrl}/articles/${id}/make-private`, {});
  }

  trash(id: number) {
    return this.http.post<ArticleResponse>(`${this.baseUrl}/articles/${id}/trash`, {});
  }

  restore(id: number) {
    return this.http.post<ArticleResponse>(`${this.baseUrl}/articles/${id}/restore`, {});
  }
}
