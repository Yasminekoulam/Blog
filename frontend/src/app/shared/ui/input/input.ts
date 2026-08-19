import { Component, computed, forwardRef, input, signal } from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';

export type InputType = 'text' | 'email' | 'password';

@Component({
  selector: 'app-input',
  standalone: true,
  templateUrl: './input.html',
  providers: [
    {
      provide: NG_VALUE_ACCESSOR,
      useExisting: forwardRef(() => Input),
      multi: true,
    },
  ],
})
export class Input implements ControlValueAccessor {
  readonly label = input('');
  readonly type = input<InputType>('text');
  readonly placeholder = input('');
  readonly errorText = input<string | null>(null);
  readonly autocomplete = input('off');

  protected readonly value = signal('');
  protected readonly disabled = signal(false);

  protected readonly inputClasses = computed(() => {
    const base =
      'w-full rounded-boutique border bg-cream-soft px-4 py-2.5 text-ink placeholder:text-ink-soft/50 ' +
      'transition-all duration-[var(--duration-fast)] ease-soft outline-none focus:shadow-md focus:shadow-rose/20 ' +
      'disabled:opacity-50';
    const border = this.errorText()
      ? 'border-rose-deep focus:border-rose-deep'
      : 'border-blush focus:border-rose-deep';
    return `${base} ${border}`;
  });

  private onChange: (value: string) => void = () => undefined;
  private onTouched: () => void = () => undefined;

  writeValue(value: string): void {
    this.value.set(value ?? '');
  }

  registerOnChange(fn: (value: string) => void): void {
    this.onChange = fn;
  }

  registerOnTouched(fn: () => void): void {
    this.onTouched = fn;
  }

  setDisabledState(isDisabled: boolean): void {
    this.disabled.set(isDisabled);
  }

  protected handleInput(event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    this.value.set(value);
    this.onChange(value);
  }

  protected handleBlur(): void {
    this.onTouched();
  }
}
