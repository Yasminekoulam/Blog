import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API_BASE_URL } from '../../../core/config/api.config';
import { Page } from '../../../core/models/page.model';
import { ConversationResponse, StartConversationRequest } from './conversation.model';

@Injectable({ providedIn: 'root' })
export class ConversationApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  startOrGet(request: StartConversationRequest) {
    return this.http.post<ConversationResponse>(`${this.baseUrl}/conversations`, request);
  }

  listMine(page = 0, size = 30) {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<Page<ConversationResponse>>(`${this.baseUrl}/conversations/mine`, { params });
  }
}
