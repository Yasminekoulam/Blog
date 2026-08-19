export interface MessageResponse {
  id: number;
  conversationId: number;
  senderId: number;
  senderUsername: string;
  content: string;
  createdAt: string;
}

export interface MessageCreateRequest {
  content: string;
}
