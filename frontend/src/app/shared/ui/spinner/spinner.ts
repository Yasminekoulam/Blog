import { Component, computed, input } from '@angular/core';

@Component({
  selector: 'app-spinner',
  standalone: true,
  template: `
    <span
      [class]="'inline-block animate-spin rounded-full border-2 border-rose border-t-rose-deep ' + sizeClasses()"
      role="status"
      aria-label="Loading"
    ></span>
  `,
})
export class Spinner {
  readonly size = input<'sm' | 'md' | 'lg'>('md');

  protected readonly sizeClasses = computed(() => {
    const sizes = { sm: 'h-4 w-4', md: 'h-6 w-6', lg: 'h-10 w-10' } as const;
    return sizes[this.size()];
  });
}
