import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Button } from '../../shared/ui/button/button';

@Component({
  selector: 'app-home-page',
  standalone: true,
  imports: [RouterLink, Button],
  templateUrl: './home.page.html',
})
export class HomePage {}
