import { Injectable, inject } from '@angular/core';
import { Client, type IMessage } from '@stomp/stompjs';
import { Subject } from 'rxjs';
import { WS_BASE_URL } from '../../../core/config/api.config';
import { AuthStore } from '../../auth/data/auth.store';
import { MessageResponse } from './message.model';

/**
 * Thin wrapper around a single STOMP-over-WebSocket connection to /user/queue/messages.
 * The backend authenticates the STOMP CONNECT frame via a native "Authorization" header
 * (see StompAuthChannelInterceptor) rather than a query param or subprotocol.
 */
@Injectable({ providedIn: 'root' })
export class RealtimeService {
  private readonly wsUrl = inject(WS_BASE_URL);
  private readonly authStore = inject(AuthStore);

  private client: Client | null = null;
  private readonly incoming = new Subject<MessageResponse>();
  readonly incoming$ = this.incoming.asObservable();

  connect(): void {
    if (this.client?.active) return;
    const token = this.authStore.accessToken();
    if (!token) return;

    this.client = new Client({
      brokerURL: this.wsUrl,
      connectHeaders: { Authorization: `Bearer ${token}` },
      reconnectDelay: 5000,
      onConnect: () => {
        this.client?.subscribe('/user/queue/messages', (frame: IMessage) => {
          this.incoming.next(JSON.parse(frame.body) as MessageResponse);
        });
      },
    });
    this.client.activate();
  }

  disconnect(): void {
    this.client?.deactivate();
    this.client = null;
  }
}
