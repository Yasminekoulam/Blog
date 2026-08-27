import { Component, computed, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { ActivatedRoute } from '@angular/router';
import { AuthStore } from '../../auth/data/auth.store';
import { NotesDrawerStore } from '../../collections/data/notes-drawer.store';
import { Avatar } from '../../../shared/ui/avatar/avatar';
import { Badge } from '../../../shared/ui/badge/badge';
import { Button } from '../../../shared/ui/button/button';
import { Spinner } from '../../../shared/ui/spinner/spinner';
import { ArticleApi } from '../data/article.api';
import { ArticleResponse } from '../data/article.model';
import { ReadingProgressApi } from '../data/reading-progress.api';
import { ReadingProgressResponse } from '../data/reading-progress.model';
import { CommentSection } from '../ui/comment-section';
import { LikeButton } from '../ui/like-button';
import { ReadingProgressBar } from '../ui/reading-progress-bar';

@Component({
  selector: 'app-article-detail-page',
  standalone: true,
  imports: [RouterLink, Avatar, Badge, Button, Spinner, LikeButton, CommentSection, ReadingProgressBar],
  templateUrl: './article-detail.page.html',
})
export class ArticleDetailPage {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly articleApi = inject(ArticleApi);
  private readonly readingProgressApi = inject(ReadingProgressApi);
  protected readonly authStore = inject(AuthStore);
  protected readonly notesDrawer = inject(NotesDrawerStore);

  protected readonly article = signal<ArticleResponse | null>(null);
  protected readonly loading = signal(true);
  protected readonly notFound = signal(false);
  protected readonly readingProgress = signal<ReadingProgressResponse | null>(null);

  protected readonly isOwner = computed(
    () => this.article()?.authorUsername === this.authStore.username(),
  );
  protected readonly trackProgress = computed(
    () => this.article()?.status === 'PUBLISHED' && this.authStore.isAuthenticated() && !this.isOwner(),
  );

  constructor() {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.articleApi.getById(id).subscribe({
      next: (article) => {
        this.article.set(article);
        this.loading.set(false);
        if (article.status === 'PUBLISHED' && this.authStore.isAuthenticated()) {
          this.readingProgressApi.getMine(id).subscribe({
            next: (progress) => this.readingProgress.set(progress),
            error: () => undefined,
          });
        }
      },
      error: () => {
        this.notFound.set(true);
        this.loading.set(false);
      },
    });
  }

  protected saveToNotes(): void {
    if (!this.authStore.isAuthenticated()) {
      this.router.navigateByUrl('/login');
      return;
    }
    const article = this.article();
    if (article) {
      this.notesDrawer.open(article.id);
    }
  }
}
