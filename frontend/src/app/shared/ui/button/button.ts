import { Component, computed, input } from '@angular/core';

export type ButtonVariant = 'primary' | 'secondary' | 'ghost';
export type ButtonSize = 'sm' | 'md' | 'lg';

const VARIANT_CLASSES: Record<ButtonVariant, string> = {
  primary:
    'bg-rose-deep text-cream-soft hover:bg-ink hover:shadow-lg hover:shadow-rose-deep/20 hover:-translate-y-0.5',
  secondary:
    'bg-blush text-ink border border-rose hover:bg-rose hover:-translate-y-0.5 hover:shadow-md hover:shadow-rose/30',
  ghost: 'bg-transparent text-ink-soft hover:text-ink hover:bg-blush/60',
};

const SIZE_CLASSES: Record<ButtonSize, string> = {
  sm: 'px-4 py-1.5 text-sm gap-1.5',
  md: 'px-6 py-2.5 text-sm gap-2',
  lg: 'px-8 py-3 text-base gap-2',
};

@Component({
  selector: 'app-button',
  standalone: true,
  templateUrl: './button.html',
})
export class Button {
  readonly variant = input<ButtonVariant>('primary');
  readonly size = input<ButtonSize>('md');
  readonly type = input<'button' | 'submit'>('button');
  readonly disabled = input(false);
  readonly loading = input(false);

  protected readonly classes = computed(
    () =>
      `inline-flex items-center justify-center rounded-full font-medium tracking-wide ` +
      `transition-all duration-[var(--duration-base)] ease-soft disabled:opacity-50 disabled:pointer-events-none ` +
      `disabled:translate-y-0 disabled:shadow-none ${VARIANT_CLASSES[this.variant()]} ${SIZE_CLASSES[this.size()]}`,
  );
}
