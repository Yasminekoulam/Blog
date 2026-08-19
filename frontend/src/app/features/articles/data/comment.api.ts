import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API_BASE_URL } from '../../../core/config/api.config';
import { Page } from '../../../core/models/page.model';
import { CommentCreateRequest, CommentResponse } from './comment.model';

@Injectable({ providedIn: 'root' })
export class CommentApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  list(articleId: number, page = 0, size = 20) {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<Page<CommentResponse>>(`${this.baseUrl}/articles/${articleId}/comments`, { params });
  }

  create(articleId: number, request: CommentCreateRequest) {
    return this.http.post<CommentResponse>(`${this.baseUrl}/articles/${articleId}/comments`, request);
  }

  delete(articleId: number, commentId: number) {
    return this.http.delete<void>(`${this.baseUrl}/articles/${articleId}/comments/${commentId}`);
  }
}
