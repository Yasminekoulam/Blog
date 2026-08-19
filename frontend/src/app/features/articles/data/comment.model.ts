export interface CommentResponse {
  id: number;
  content: string;
  authorId: number;
  authorUsername: string;
  createdAt: string;
}

export interface CommentCreateRequest {
  content: string;
}
