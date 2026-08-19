import { Component, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { AuthStore } from '../../features/auth/data/auth.store';
import { NotesDrawerStore } from '../../features/collections/data/notes-drawer.store';
import { Avatar } from '../../shared/ui/avatar/avatar';
import { Button } from '../../shared/ui/button/button';

@Component({
  selector: 'app-nav',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, Avatar, Button],
  templateUrl: './nav.html',
})
export class Nav {
  protected readonly authStore = inject(AuthStore);
  protected readonly notesDrawer = inject(NotesDrawerStore);
  private readonly router = inject(Router);

  protected logout(): void {
    this.authStore.logout();
    this.router.navigate(['/login']);
  }
}
