import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Button } from '../../shared/ui/button/button';
import { AuthStore } from '../auth/data/auth.store';

@Component({
  selector: 'app-home-page',
  standalone: true,
  imports: [RouterLink, Button],
  templateUrl: './home.page.html',
})
export class HomePage {
  protected readonly authStore = inject(AuthStore);

  protected readonly heroCta = computed(() => {
    if (!this.authStore.isAuthenticated()) {
      return { label: 'Start writing', link: ['/register'] };
    }
    if (this.authStore.role() === 'READER') {
      return { label: 'Write with us', link: ['/write'] };
    }
    return { label: 'Write a new story', link: ['/articles/new'] };
  });
}
