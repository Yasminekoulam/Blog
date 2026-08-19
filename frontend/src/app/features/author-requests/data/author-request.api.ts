import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API_BASE_URL } from '../../../core/config/api.config';
import { AuthorRequestCreateRequest, AuthorRequestResponse } from './author-request.model';

@Injectable({ providedIn: 'root' })
export class AuthorRequestApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  submit(request: AuthorRequestCreateRequest) {
    return this.http.post<AuthorRequestResponse>(`${this.baseUrl}/author-requests`, request);
  }

  listPending() {
    return this.http.get<AuthorRequestResponse[]>(`${this.baseUrl}/author-requests`);
  }

  approve(id: number) {
    return this.http.patch<AuthorRequestResponse>(`${this.baseUrl}/author-requests/${id}/approve`, {});
  }

  reject(id: number) {
    return this.http.patch<AuthorRequestResponse>(`${this.baseUrl}/author-requests/${id}/reject`, {});
  }
}
