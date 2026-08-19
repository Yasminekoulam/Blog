import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API_BASE_URL } from '../../../core/config/api.config';
import { Page } from '../../../core/models/page.model';
import { SeriesCreateRequest, SeriesResponse, SeriesUpdateRequest } from './series.model';

@Injectable({ providedIn: 'root' })
export class SeriesApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  create(request: SeriesCreateRequest) {
    return this.http.post<SeriesResponse>(`${this.baseUrl}/series`, request);
  }

  listMine(page = 0, size = 50) {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<Page<SeriesResponse>>(`${this.baseUrl}/series/mine`, { params });
  }

  getById(id: number) {
    return this.http.get<SeriesResponse>(`${this.baseUrl}/series/${id}`);
  }

  update(id: number, request: SeriesUpdateRequest) {
    return this.http.patch<SeriesResponse>(`${this.baseUrl}/series/${id}`, request);
  }

  delete(id: number) {
    return this.http.delete<void>(`${this.baseUrl}/series/${id}`);
  }
}
