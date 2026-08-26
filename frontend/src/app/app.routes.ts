import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';
import { roleGuard } from './core/guards/role.guard';

export const routes: Routes = [
  {
    path: '',
    loadComponent: () => import('./features/home/home.page').then((m) => m.HomePage),
  },
  {
    path: 'login',
    loadComponent: () => import('./features/auth/pages/login.page').then((m) => m.LoginPage),
  },
  {
    path: 'register',
    loadComponent: () =>
      import('./features/auth/pages/register.page').then((m) => m.RegisterPage),
  },
  {
    path: 'articles/new',
    canActivate: [roleGuard('AUTHOR', 'ADMIN')],
    loadComponent: () =>
      import('./features/articles/pages/article-editor.page').then((m) => m.ArticleEditorPage),
  },
  {
    path: 'articles/:id/edit',
    canActivate: [roleGuard('AUTHOR', 'ADMIN')],
    loadComponent: () =>
      import('./features/articles/pages/article-editor.page').then((m) => m.ArticleEditorPage),
  },
  {
    path: 'articles/:id',
    loadComponent: () =>
      import('./features/articles/pages/article-detail.page').then((m) => m.ArticleDetailPage),
  },
  {
    path: 'articles',
    loadComponent: () =>
      import('./features/articles/pages/article-list.page').then((m) => m.ArticleListPage),
  },
  {
    path: 'me/articles',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/articles/pages/my-articles.page').then((m) => m.MyArticlesPage),
  },
  {
    path: 'me/series',
    canActivate: [roleGuard('AUTHOR', 'ADMIN')],
    loadComponent: () => import('./features/series/pages/my-series.page').then((m) => m.MySeriesPage),
  },
  {
    path: 'write',
    canActivate: [roleGuard('READER')],
    loadComponent: () =>
      import('./features/author-requests/pages/apply-to-write.page').then((m) => m.ApplyToWritePage),
  },
  {
    path: 'admin/author-requests',
    canActivate: [roleGuard('ADMIN')],
    loadComponent: () =>
      import('./features/author-requests/pages/author-requests-admin.page').then(
        (m) => m.AuthorRequestsAdminPage,
      ),
  },
  {
    path: 'authors/:username/series/:id',
    loadComponent: () =>
      import('./features/series/pages/series-detail.page').then((m) => m.SeriesDetailPage),
  },
  {
    path: 'authors/:username',
    loadComponent: () =>
      import('./features/authors/pages/author-profile.page').then((m) => m.AuthorProfilePage),
  },
  {
    path: 'messages',
    canActivate: [authGuard],
    loadComponent: () => import('./features/messaging/pages/messages.page').then((m) => m.MessagesPage),
  },
  {
    path: '**',
    redirectTo: '',
  },
];
