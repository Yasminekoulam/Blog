import { InjectionToken } from '@angular/core';
import { environment } from '../../../environments/environment';

/** Base URL for every REST call, e.g. http://localhost:8080/api */
export const API_BASE_URL = new InjectionToken<string>('API_BASE_URL', {
  providedIn: 'root',
  factory: () => environment.apiUrl,
});

/** Base URL for the STOMP-over-WebSocket endpoint, e.g. ws://localhost:8080/ws */
export const WS_BASE_URL = new InjectionToken<string>('WS_BASE_URL', {
  providedIn: 'root',
  factory: () => environment.wsUrl,
});
