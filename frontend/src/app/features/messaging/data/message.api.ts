import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API_BASE_URL } from '../../../core/config/api.config';
import { Page } from '../../../core/models/page.model';
import { MessageCreateRequest, MessageResponse } from './message.model';

@Injectable({ providedIn: 'root' })
export class MessageApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  list(conversationId: number, page = 0, size = 50) {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<Page<MessageResponse>>(
      `${this.baseUrl}/conversations/${conversationId}/messages`,
      { params },
    );
  }

  send(conversationId: number, request: MessageCreateRequest) {
    return this.http.post<MessageResponse>(`${this.baseUrl}/conversations/${conversationId}/messages`, request);
  }
}
