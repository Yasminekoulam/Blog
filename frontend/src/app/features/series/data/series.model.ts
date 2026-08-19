export interface SeriesResponse {
  id: number;
  title: string;
  slug: string;
  description: string | null;
  authorId: number;
  createdAt: string;
}

export interface SeriesCreateRequest {
  title: string;
  description?: string;
}

export interface SeriesUpdateRequest {
  title?: string;
  description?: string;
}
