import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ActivatedRoute } from '@angular/router';
import { AuthStore } from '../../auth/data/auth.store';
import { NotesDrawerStore } from '../../collections/data/notes-drawer.store';
import { Avatar } from '../../../shared/ui/avatar/avatar';
import { Badge } from '../../../shared/ui/badge/badge';
import { Button } from '../../../shared/ui/button/button';
import { Spinner } from '../../../shared/ui/spinner/spinner';
import { ArticleApi } from '../data/article.api';
import { ArticleResponse } from '../data/article.model';
import { CommentSection } from '../ui/comment-section';
import { LikeButton } from '../ui/like-button';

@Component({
  selector: 'app-article-detail-page',
  standalone: true,
  imports: [RouterLink, Avatar, Badge, Button, Spinner, LikeButton, CommentSection],
  templateUrl: './article-detail.page.html',
})
export class ArticleDetailPage {
  private readonly route = inject(ActivatedRoute);
  private readonly articleApi = inject(ArticleApi);
  protected readonly authStore = inject(AuthStore);
  protected readonly notesDrawer = inject(NotesDrawerStore);

  protected readonly article = signal<ArticleResponse | null>(null);
  protected readonly loading = signal(true);
  protected readonly notFound = signal(false);

  protected readonly isOwner = computed(
    () => this.article()?.authorUsername === this.authStore.username(),
  );

  constructor() {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.articleApi.getById(id).subscribe({
      next: (article) => {
        this.article.set(article);
        this.loading.set(false);
      },
      error: () => {
        this.notFound.set(true);
        this.loading.set(false);
      },
    });
  }

  protected saveToNotes(): void {
    const article = this.article();
    if (article) {
      this.notesDrawer.open(article.id);
    }
  }
}
