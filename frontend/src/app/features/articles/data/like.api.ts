import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API_BASE_URL } from '../../../core/config/api.config';
import { LikeSummaryResponse } from './like.model';

@Injectable({ providedIn: 'root' })
export class LikeApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  getSummary(articleId: number) {
    return this.http.get<LikeSummaryResponse>(`${this.baseUrl}/articles/${articleId}/likes`);
  }

  like(articleId: number) {
    return this.http.post<void>(`${this.baseUrl}/articles/${articleId}/like`, {});
  }

  unlike(articleId: number) {
    return this.http.delete<void>(`${this.baseUrl}/articles/${articleId}/like`);
  }
}
