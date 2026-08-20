import { Component } from '@angular/core';
import { BecomeAuthorCard } from '../ui/become-author-card';

@Component({
  selector: 'app-apply-to-write-page',
  standalone: true,
  imports: [BecomeAuthorCard],
  template: `<app-become-author-card />`,
})
export class ApplyToWritePage {}
