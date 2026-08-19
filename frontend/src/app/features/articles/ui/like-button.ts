import { Component, OnInit, inject, input, signal } from '@angular/core';
import { Router } from '@angular/router';
import { AuthStore } from '../../auth/data/auth.store';
import { LikeApi } from '../data/like.api';

@Component({
  selector: 'app-like-button',
  standalone: true,
  templateUrl: './like-button.html',
})
export class LikeButton implements OnInit {
  private readonly likeApi = inject(LikeApi);
  private readonly authStore = inject(AuthStore);
  private readonly router = inject(Router);

  readonly articleId = input.required<number>();

  protected readonly count = signal(0);
  protected readonly liked = signal(false);
  protected readonly bouncing = signal(false);
  protected readonly loading = signal(true);

  ngOnInit(): void {
    this.likeApi.getSummary(this.articleId()).subscribe({
      next: (summary) => {
        this.count.set(summary.count);
        this.liked.set(summary.likedByCaller);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  protected toggle(): void {
    if (!this.authStore.isAuthenticated()) {
      this.router.navigateByUrl('/login');
      return;
    }

    const wasLiked = this.liked();
    this.liked.set(!wasLiked);
    this.count.update((c) => (wasLiked ? c - 1 : c + 1));

    if (!wasLiked) {
      this.bouncing.set(true);
      setTimeout(() => this.bouncing.set(false), 450);
    }

    const request = wasLiked
      ? this.likeApi.unlike(this.articleId())
      : this.likeApi.like(this.articleId());

    request.subscribe({
      error: () => {
        this.liked.set(wasLiked);
        this.count.update((c) => (wasLiked ? c + 1 : c - 1));
      },
    });
  }
}
