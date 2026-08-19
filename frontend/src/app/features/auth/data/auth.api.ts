import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API_BASE_URL } from '../../../core/config/api.config';
import {
  AuthResponse,
  LoginRequest,
  RefreshRequest,
  RegisterRequest,
  UserResponse,
  UserUpdateRequest,
} from './auth.model';

@Injectable({ providedIn: 'root' })
export class AuthApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  register(request: RegisterRequest) {
    return this.http.post<AuthResponse>(`${this.baseUrl}/auth/register`, request);
  }

  login(request: LoginRequest) {
    return this.http.post<AuthResponse>(`${this.baseUrl}/auth/login`, request);
  }

  refresh(request: RefreshRequest) {
    return this.http.post<AuthResponse>(`${this.baseUrl}/auth/refresh`, request);
  }

  logout(request: RefreshRequest) {
    return this.http.post<void>(`${this.baseUrl}/auth/logout`, request);
  }

  me() {
    return this.http.get<UserResponse>(`${this.baseUrl}/users/me`);
  }

  updateMe(request: UserUpdateRequest) {
    return this.http.patch<UserResponse>(`${this.baseUrl}/users/me`, request);
  }
}
