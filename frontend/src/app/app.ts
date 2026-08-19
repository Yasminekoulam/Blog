import { Component } from '@angular/core';
import { AppShell } from './layout/shell/app-shell';

@Component({
  selector: 'app-root',
  imports: [AppShell],
  templateUrl: './app.html',
})
export class App {}
