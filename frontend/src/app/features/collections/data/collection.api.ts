import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API_BASE_URL } from '../../../core/config/api.config';
import { Page } from '../../../core/models/page.model';
import { ArticleSummaryResponse } from '../../articles/data/article.model';
import { CollectionCreateRequest, CollectionResponse, CollectionUpdateRequest } from './collection.model';

@Injectable({ providedIn: 'root' })
export class CollectionApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  listMine() {
    return this.http.get<Page<CollectionResponse>>(`${this.baseUrl}/collections/mine`, {
      params: { size: 50 },
    });
  }

  create(request: CollectionCreateRequest) {
    return this.http.post<CollectionResponse>(`${this.baseUrl}/collections`, request);
  }

  update(id: number, request: CollectionUpdateRequest) {
    return this.http.patch<CollectionResponse>(`${this.baseUrl}/collections/${id}`, request);
  }

  delete(id: number) {
    return this.http.delete<void>(`${this.baseUrl}/collections/${id}`);
  }

  listArticles(id: number) {
    return this.http.get<ArticleSummaryResponse[]>(`${this.baseUrl}/collections/${id}/articles`);
  }

  addArticle(id: number, articleId: number) {
    return this.http.post<void>(`${this.baseUrl}/collections/${id}/articles/${articleId}`, {});
  }

  removeArticle(id: number, articleId: number) {
    return this.http.delete<void>(`${this.baseUrl}/collections/${id}/articles/${articleId}`);
  }
}
