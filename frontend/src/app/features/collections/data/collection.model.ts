export interface CollectionResponse {
  id: number;
  name: string;
  isDefault: boolean;
  createdAt: string;
}

export interface CollectionCreateRequest {
  name: string;
}

export interface CollectionUpdateRequest {
  name: string;
}
