import { Component, effect, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Button } from '../../../shared/ui/button/button';
import { Drawer } from '../../../shared/ui/drawer/drawer';
import { Spinner } from '../../../shared/ui/spinner/spinner';
import { CollectionsStore } from '../data/collections.store';
import { NotesDrawerStore } from '../data/notes-drawer.store';

@Component({
  selector: 'app-private-notes-drawer',
  standalone: true,
  imports: [FormsModule, RouterLink, Drawer, Button, Spinner],
  templateUrl: './private-notes-drawer.html',
})
export class PrivateNotesDrawer {
  protected readonly drawerStore = inject(NotesDrawerStore);
  protected readonly collectionsStore = inject(CollectionsStore);

  protected newCollectionName = '';
  protected readonly creating = signal(false);
  protected readonly expandedId = signal<number | null>(null);
  protected readonly justAdded = signal<Set<number>>(new Set());
  protected readonly renamingId = signal<number | null>(null);
  protected renameDraft = '';

  constructor() {
    effect(() => {
      if (this.drawerStore.isOpen()) {
        this.collectionsStore.loadMine();
        this.justAdded.set(new Set());
      }
    });
  }

  protected createCollection(): void {
    const name = this.newCollectionName.trim();
    if (!name) return;
    this.creating.set(true);
    this.collectionsStore.create(name).subscribe({
      next: () => {
        this.newCollectionName = '';
        this.creating.set(false);
      },
      error: () => this.creating.set(false),
    });
  }

  protected startRename(id: number, currentName: string): void {
    this.renamingId.set(id);
    this.renameDraft = currentName;
  }

  protected confirmRename(id: number): void {
    const name = this.renameDraft.trim();
    if (name) {
      this.collectionsStore.rename(id, name).subscribe();
    }
    this.renamingId.set(null);
  }

  protected remove(id: number): void {
    if (!confirm('Delete this collection? Its saved articles will be un-saved, not deleted.')) return;
    this.collectionsStore.remove(id).subscribe();
  }

  protected toggleExpand(id: number): void {
    const next = this.expandedId() === id ? null : id;
    this.expandedId.set(next);
    if (next && !this.collectionsStore.articlesByCollection()[next]) {
      this.collectionsStore.loadArticles(next);
    }
  }

  protected addActiveArticle(collectionId: number): void {
    const articleId = this.drawerStore.activeArticleId();
    if (!articleId) return;
    this.collectionsStore.addArticle(collectionId, articleId).subscribe({
      next: () => this.justAdded.update((set) => new Set(set).add(collectionId)),
      error: () => this.justAdded.update((set) => new Set(set).add(collectionId)),
    });
  }

  protected removeArticleFromCollection(collectionId: number, articleId: number): void {
    this.collectionsStore.removeArticle(collectionId, articleId).subscribe();
  }
}
