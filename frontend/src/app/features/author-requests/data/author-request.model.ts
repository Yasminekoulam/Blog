export type AuthorRequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED';

export interface AuthorRequestResponse {
  id: number;
  username: string;
  status: AuthorRequestStatus;
  motivation: string;
  createdAt: string;
  reviewedAt: string | null;
}

export interface AuthorRequestCreateRequest {
  motivation: string;
}
