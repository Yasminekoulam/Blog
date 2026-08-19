export type ArticleStatus = 'DRAFT' | 'PUBLISHED' | 'PRIVATE' | 'TRASHED';

export interface ArticleSummaryResponse {
  id: number;
  title: string;
  slug: string;
  excerpt: string | null;
  coverImageUrl: string | null;
  status: ArticleStatus;
  authorId: number;
  authorUsername: string;
  categoryId: number | null;
  categoryName: string | null;
  tagNames: string[];
  seriesId: number | null;
  publishedAt: string | null;
  createdAt: string;
}

export interface ArticleResponse extends ArticleSummaryResponse {
  content: string | null;
  commentsEnabled: boolean;
  updatedAt: string;
}

export interface ArticleCreateRequest {
  title: string;
  content?: string;
  excerpt?: string;
  coverImageUrl?: string;
  categoryId?: number | null;
  tagIds?: number[];
  seriesId?: number | null;
}

export interface ArticleUpdateRequest {
  title?: string;
  content?: string;
  excerpt?: string;
  coverImageUrl?: string;
  categoryId?: number | null;
  tagIds?: number[];
  seriesId?: number | null;
  commentsEnabled?: boolean;
}
