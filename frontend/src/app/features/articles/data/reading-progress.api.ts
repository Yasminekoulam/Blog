import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API_BASE_URL } from '../../../core/config/api.config';
import { ReadingProgressHeartbeatRequest, ReadingProgressResponse } from './reading-progress.model';

@Injectable({ providedIn: 'root' })
export class ReadingProgressApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  heartbeat(articleId: number, request: ReadingProgressHeartbeatRequest) {
    return this.http.post<void>(`${this.baseUrl}/articles/${articleId}/reading-progress`, request);
  }

  getMine(articleId: number) {
    return this.http.get<ReadingProgressResponse>(`${this.baseUrl}/articles/${articleId}/reading-progress/mine`);
  }
}
