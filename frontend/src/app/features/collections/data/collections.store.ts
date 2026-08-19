import { Injectable, inject, signal } from '@angular/core';
import { tap } from 'rxjs';
import { ArticleSummaryResponse } from '../../articles/data/article.model';
import { CollectionApi } from './collection.api';
import { CollectionResponse } from './collection.model';

/** Shared "Private Notes" state: the signed-in user's collections, opened both from the nav and from article detail. */
@Injectable({ providedIn: 'root' })
export class CollectionsStore {
  private readonly api = inject(CollectionApi);

  readonly collections = signal<CollectionResponse[]>([]);
  readonly loading = signal(false);
  readonly articlesByCollection = signal<Record<number, ArticleSummaryResponse[]>>({});

  loadMine(): void {
    this.loading.set(true);
    this.api.listMine().subscribe({
      next: (page) => {
        this.collections.set(page.content);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  create(name: string) {
    return this.api
      .create({ name })
      .pipe(tap((created) => this.collections.update((list) => [...list, created])));
  }

  rename(id: number, name: string) {
    return this.api
      .update(id, { name })
      .pipe(tap((updated) => this.collections.update((list) => list.map((c) => (c.id === id ? updated : c)))));
  }

  remove(id: number) {
    return this.api.delete(id).pipe(
      tap(() => {
        this.collections.update((list) => list.filter((c) => c.id !== id));
        this.articlesByCollection.update((map) => {
          const { [id]: _removed, ...rest } = map;
          return rest;
        });
      }),
    );
  }

  loadArticles(collectionId: number): void {
    this.api.listArticles(collectionId).subscribe((articles) => {
      this.articlesByCollection.update((map) => ({ ...map, [collectionId]: articles }));
    });
  }

  addArticle(collectionId: number, articleId: number) {
    return this.api.addArticle(collectionId, articleId);
  }

  removeArticle(collectionId: number, articleId: number) {
    return this.api.removeArticle(collectionId, articleId).pipe(
      tap(() => {
        this.articlesByCollection.update((map) => ({
          ...map,
          [collectionId]: (map[collectionId] ?? []).filter((a) => a.id !== articleId),
        }));
      }),
    );
  }
}
