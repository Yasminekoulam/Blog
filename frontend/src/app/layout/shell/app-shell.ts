import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { PrivateNotesDrawer } from '../../features/collections/ui/private-notes-drawer';
import { Nav } from '../nav/nav';
import { Footer } from '../footer/footer';

@Component({
  selector: 'app-shell',
  standalone: true,
  imports: [RouterOutlet, Nav, Footer, PrivateNotesDrawer],
  templateUrl: './app-shell.html',
})
export class AppShell {}
