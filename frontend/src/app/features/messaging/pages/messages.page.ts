import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Subscription } from 'rxjs';
import { AuthStore } from '../../auth/data/auth.store';
import { Avatar } from '../../../shared/ui/avatar/avatar';
import { Button } from '../../../shared/ui/button/button';
import { Spinner } from '../../../shared/ui/spinner/spinner';
import { ConversationApi } from '../data/conversation.api';
import { ConversationResponse } from '../data/conversation.model';
import { MessageApi } from '../data/message.api';
import { MessageResponse } from '../data/message.model';
import { RealtimeService } from '../data/realtime.service';

@Component({
  selector: 'app-messages-page',
  standalone: true,
  imports: [FormsModule, Avatar, Button, Spinner],
  templateUrl: './messages.page.html',
})
export class MessagesPage implements OnInit, OnDestroy {
  private readonly conversationApi = inject(ConversationApi);
  private readonly messageApi = inject(MessageApi);
  private readonly realtime = inject(RealtimeService);
  protected readonly authStore = inject(AuthStore);

  protected readonly conversations = signal<ConversationResponse[]>([]);
  protected readonly loadingConversations = signal(true);
  protected readonly activeConversation = signal<ConversationResponse | null>(null);
  protected readonly messages = signal<MessageResponse[]>([]);
  protected readonly loadingMessages = signal(false);
  protected readonly sending = signal(false);
  protected readonly startingWith = signal(false);

  protected draft = '';
  protected newRecipient = '';

  protected readonly activeConversationId = computed(() => this.activeConversation()?.id ?? null);

  private incomingSub?: Subscription;

  ngOnInit(): void {
    this.loadConversations();
    this.realtime.connect();
    this.incomingSub = this.realtime.incoming$.subscribe((message) => this.handleIncoming(message));
  }

  ngOnDestroy(): void {
    this.incomingSub?.unsubscribe();
    this.realtime.disconnect();
  }

  private loadConversations(): void {
    this.loadingConversations.set(true);
    this.conversationApi.listMine().subscribe({
      next: (page) => {
        this.conversations.set(page.content);
        this.loadingConversations.set(false);
      },
      error: () => this.loadingConversations.set(false),
    });
  }

  private handleIncoming(message: MessageResponse): void {
    if (message.conversationId === this.activeConversationId()) {
      this.messages.update((list) => [...list, message]);
    }
    this.conversations.update((list) =>
      list.map((c) => (c.id === message.conversationId ? { ...c, lastMessage: message } : c)),
    );
  }

  protected selectConversation(conversation: ConversationResponse): void {
    this.activeConversation.set(conversation);
    this.loadingMessages.set(true);
    this.messageApi.list(conversation.id).subscribe({
      next: (page) => {
        this.messages.set([...page.content].reverse());
        this.loadingMessages.set(false);
      },
      error: () => this.loadingMessages.set(false),
    });
  }

  protected startConversation(): void {
    const recipientUsername = this.newRecipient.trim();
    if (!recipientUsername) return;

    this.startingWith.set(true);
    this.conversationApi.startOrGet({ recipientUsername }).subscribe({
      next: (conversation) => {
        this.startingWith.set(false);
        this.newRecipient = '';
        if (!this.conversations().some((c) => c.id === conversation.id)) {
          this.conversations.update((list) => [conversation, ...list]);
        }
        this.selectConversation(conversation);
      },
      error: () => this.startingWith.set(false),
    });
  }

  protected send(): void {
    const conversation = this.activeConversation();
    const content = this.draft.trim();
    if (!conversation || !content) return;

    this.sending.set(true);
    this.messageApi.send(conversation.id, { content }).subscribe({
      next: (message) => {
        this.messages.update((list) => [...list, message]);
        this.conversations.update((list) =>
          list.map((c) => (c.id === conversation.id ? { ...c, lastMessage: message } : c)),
        );
        this.draft = '';
        this.sending.set(false);
      },
      error: () => this.sending.set(false),
    });
  }
}
