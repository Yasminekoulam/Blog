import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API_BASE_URL } from '../config/api.config';
import { CategoryResponse, TagResponse } from '../models/taxonomy.model';

@Injectable({ providedIn: 'root' })
export class TaxonomyApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  listCategories() {
    return this.http.get<CategoryResponse[]>(`${this.baseUrl}/categories`);
  }

  listTags() {
    return this.http.get<TagResponse[]>(`${this.baseUrl}/tags`);
  }
}
