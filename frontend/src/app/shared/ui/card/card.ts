import { Component, computed, input } from '@angular/core';

@Component({
  selector: 'app-card',
  standalone: true,
  templateUrl: './card.html',
})
export class Card {
  /** Whether the card lifts + gains a soft shadow on hover — for clickable cards like article previews. */
  readonly hoverable = input(false);
  readonly padded = input(true);

  protected readonly classes = computed(() => {
    const base = 'rounded-boutique-lg bg-cream-soft border border-blush transition-all duration-[var(--duration-base)] ease-soft';
    const padding = this.padded() ? 'p-6' : '';
    const hover = this.hoverable()
      ? 'hover:-translate-y-1 hover:shadow-xl hover:shadow-ink/5 hover:border-rose cursor-pointer'
      : '';
    return `${base} ${padding} ${hover}`;
  });
}
