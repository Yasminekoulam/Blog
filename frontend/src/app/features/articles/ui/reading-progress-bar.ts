import { Component, OnDestroy, OnInit, inject, input, signal } from '@angular/core';
import { ReadingProgressApi } from '../data/reading-progress.api';

const HEARTBEAT_INTERVAL_MS = 15_000;

/**
 * A slim top-of-page reading bar. Its width always reflects live scroll depth;
 * when `tracking` is enabled (signed-in reader, published article) it also POSTs
 * periodic heartbeats — secondsDelta since the last tick, plus the max scroll
 * depth reached — matching the Redis buffer's accumulate-seconds/max-percent logic.
 */
@Component({
  selector: 'app-reading-progress-bar',
  standalone: true,
  template: `
    <div class="fixed left-0 top-0 z-30 h-[3px] w-full bg-transparent" aria-hidden="true">
      <div
        class="h-full bg-gradient-to-r from-rose to-rose-deep transition-[width] duration-150 ease-soft"
        [style.width.%]="percent()"
      ></div>
    </div>
  `,
})
export class ReadingProgressBar implements OnInit, OnDestroy {
  private readonly api = inject(ReadingProgressApi);

  readonly articleId = input.required<number>();
  readonly tracking = input(false);

  protected readonly percent = signal(0);

  private lastHeartbeatAt = 0;
  private heartbeatTimer?: ReturnType<typeof setInterval>;
  private readonly onScroll = () => this.updatePercent();

  ngOnInit(): void {
    this.updatePercent();
    window.addEventListener('scroll', this.onScroll, { passive: true });

    if (this.tracking()) {
      this.lastHeartbeatAt = Date.now();
      this.heartbeatTimer = setInterval(() => this.sendHeartbeat(), HEARTBEAT_INTERVAL_MS);
    }
  }

  ngOnDestroy(): void {
    window.removeEventListener('scroll', this.onScroll);
    if (this.heartbeatTimer) clearInterval(this.heartbeatTimer);
    if (this.tracking()) this.sendHeartbeat();
  }

  private updatePercent(): void {
    const doc = document.documentElement;
    const scrollable = doc.scrollHeight - doc.clientHeight;
    const raw = scrollable > 0 ? (doc.scrollTop / scrollable) * 100 : 0;
    this.percent.set(Math.min(100, Math.max(0, Math.round(raw))));
  }

  private sendHeartbeat(): void {
    if (document.visibilityState !== 'visible') return;

    const now = Date.now();
    const secondsDelta = Math.round((now - this.lastHeartbeatAt) / 1000);
    this.lastHeartbeatAt = now;
    if (secondsDelta <= 0) return;

    this.api
      .heartbeat(this.articleId(), { secondsDelta, positionPercent: this.percent() })
      .subscribe({ error: () => undefined });
  }
}
