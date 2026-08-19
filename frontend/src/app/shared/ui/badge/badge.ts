import { Component, computed, input } from '@angular/core';

export type BadgeTone = 'rose' | 'gold' | 'neutral';

@Component({
  selector: 'app-badge',
  standalone: true,
  template: `<span [class]="classes()"><ng-content /></span>`,
})
export class Badge {
  readonly tone = input<BadgeTone>('neutral');

  protected readonly classes = computed(() => {
    const base = 'inline-flex items-center rounded-full px-3 py-1 text-xs font-medium tracking-wide uppercase';
    const tones: Record<BadgeTone, string> = {
      rose: 'bg-rose/40 text-rose-deep',
      gold: 'bg-gold/25 text-ink',
      neutral: 'bg-blush text-ink-soft',
    };
    return `${base} ${tones[this.tone()]}`;
  });
}
