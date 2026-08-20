import { Component, OnInit, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AppError } from '../../../core/models/app-error.model';
import { AuthStore } from '../../auth/data/auth.store';
import { Avatar } from '../../../shared/ui/avatar/avatar';
import { Button } from '../../../shared/ui/button/button';
import { Spinner } from '../../../shared/ui/spinner/spinner';
import { CommentApi } from '../data/comment.api';
import { CommentResponse } from '../data/comment.model';

@Component({
  selector: 'app-comment-section',
  standalone: true,
  imports: [FormsModule, RouterLink, Avatar, Button, Spinner],
  templateUrl: './comment-section.html',
})
export class CommentSection implements OnInit {
  private readonly commentApi = inject(CommentApi);
  protected readonly authStore = inject(AuthStore);

  readonly articleId = input.required<number>();

  protected readonly comments = signal<CommentResponse[]>([]);
  protected readonly loading = signal(true);
  protected readonly loadError = signal<string | null>(null);
  protected readonly posting = signal(false);
  protected readonly postError = signal<string | null>(null);
  protected readonly deleteError = signal<string | null>(null);
  protected draft = '';

  ngOnInit(): void {
    this.commentApi.list(this.articleId()).subscribe({
      next: (page) => {
        this.comments.set(page.content);
        this.loading.set(false);
      },
      error: (err: AppError) => {
        this.loadError.set(err.detail || 'Comments could not be loaded.');
        this.loading.set(false);
      },
    });
  }

  protected submit(): void {
    const content = this.draft.trim();
    if (!content) return;

    this.posting.set(true);
    this.postError.set(null);
    this.commentApi.create(this.articleId(), { content }).subscribe({
      next: (comment) => {
        this.comments.update((list) => [comment, ...list]);
        this.draft = '';
        this.posting.set(false);
      },
      error: (err: AppError) => {
        this.postError.set(err.detail || 'Your comment could not be posted. Please try again.');
        this.posting.set(false);
      },
    });
  }

  protected remove(commentId: number): void {
    this.deleteError.set(null);
    this.commentApi.delete(this.articleId(), commentId).subscribe({
      next: () => this.comments.update((list) => list.filter((c) => c.id !== commentId)),
      error: (err: AppError) => this.deleteError.set(err.detail || 'That comment could not be deleted.'),
    });
  }

  protected canDelete(comment: CommentResponse): boolean {
    return this.authStore.username() === comment.authorUsername || this.authStore.role() === 'ADMIN';
  }
}
