import { Injectable, signal } from '@angular/core';

/** Tracks whether the "Private Notes" drawer is open, and which article (if any) it should offer to save. */
@Injectable({ providedIn: 'root' })
export class NotesDrawerStore {
  readonly isOpen = signal(false);
  readonly activeArticleId = signal<number | null>(null);

  open(articleId?: number): void {
    this.activeArticleId.set(articleId ?? null);
    this.isOpen.set(true);
  }

  close(): void {
    this.isOpen.set(false);
  }
}
