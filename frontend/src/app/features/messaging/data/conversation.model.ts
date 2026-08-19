import { MessageResponse } from './message.model';

export interface ConversationResponse {
  id: number;
  otherParticipantUsername: string;
  createdAt: string;
  lastMessage: MessageResponse | null;
}

export interface StartConversationRequest {
  recipientUsername: string;
}
