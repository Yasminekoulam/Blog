import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { TaxonomyApi } from '../../../core/data/taxonomy.api';
import { CategoryResponse, TagResponse } from '../../../core/models/taxonomy.model';
import { Badge } from '../../../shared/ui/badge/badge';
import { Button } from '../../../shared/ui/button/button';
import { Card } from '../../../shared/ui/card/card';
import { Input } from '../../../shared/ui/input/input';
import { Spinner } from '../../../shared/ui/spinner/spinner';
import { ArticleApi } from '../data/article.api';
import { ArticleResponse } from '../data/article.model';
import { SeriesApi } from '../../series/data/series.api';
import { SeriesResponse } from '../../series/data/series.model';

@Component({
  selector: 'app-article-editor-page',
  standalone: true,
  imports: [ReactiveFormsModule, FormsModule, RouterLink, Badge, Button, Card, Input, Spinner],
  templateUrl: './article-editor.page.html',
})
export class ArticleEditorPage implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly articleApi = inject(ArticleApi);
  private readonly taxonomyApi = inject(TaxonomyApi);
  private readonly seriesApi = inject(SeriesApi);

  protected readonly articleId = signal<number | null>(null);
  protected readonly article = signal<ArticleResponse | null>(null);
  protected readonly categories = signal<CategoryResponse[]>([]);
  protected readonly tags = signal<TagResponse[]>([]);
  protected readonly seriesList = signal<SeriesResponse[]>([]);
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly actionError = signal<string | null>(null);

  protected readonly creatingSeries = signal(false);
  protected newSeriesTitle = '';

  protected readonly form = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.maxLength(255)]],
    excerpt: ['', Validators.maxLength(500)],
    coverImageUrl: [''],
    categoryId: this.fb.control<number | null>(null),
    seriesId: this.fb.control<number | null>(null),
    content: [''],
  });

  protected readonly selectedTagIds = signal<Set<number>>(new Set());

  ngOnInit(): void {
    this.taxonomyApi.listCategories().subscribe((categories) => this.categories.set(categories));
    this.taxonomyApi.listTags().subscribe((tags) => {
      this.tags.set(tags);
      this.syncSelectedTagsFromArticle();
    });
    this.seriesApi.listMine().subscribe((page) => this.seriesList.set(page.content));

    const idParam = this.route.snapshot.paramMap.get('id');
    if (!idParam) {
      this.loading.set(false);
      return;
    }

    const id = Number(idParam);
    this.articleId.set(id);
    this.articleApi.getById(id).subscribe({
      next: (article) => {
        this.article.set(article);
        this.form.patchValue({
          title: article.title,
          excerpt: article.excerpt ?? '',
          coverImageUrl: article.coverImageUrl ?? '',
          categoryId: article.categoryId,
          seriesId: article.seriesId,
          content: article.content ?? '',
        });
        this.syncSelectedTagsFromArticle();
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  protected createSeries(): void {
    const title = this.newSeriesTitle.trim();
    if (!title) return;

    this.creatingSeries.set(true);
    this.seriesApi.create({ title }).subscribe({
      next: (created) => {
        this.seriesList.update((list) => [created, ...list]);
        this.form.patchValue({ seriesId: created.id });
        this.newSeriesTitle = '';
        this.creatingSeries.set(false);
      },
      error: () => this.creatingSeries.set(false),
    });
  }

  /** ArticleResponse only carries tag *names*; resolve them to ids once both the article and the tag list have loaded. */
  private syncSelectedTagsFromArticle(): void {
    const article = this.article();
    if (!article || this.tags().length === 0) return;
    const ids = this.tags()
      .filter((tag) => article.tagNames.includes(tag.name))
      .map((tag) => tag.id);
    this.selectedTagIds.set(new Set(ids));
  }

  protected toggleTag(tagId: number): void {
    this.selectedTagIds.update((current) => {
      const next = new Set(current);
      next.has(tagId) ? next.delete(tagId) : next.add(tagId);
      return next;
    });
  }

  protected isTagSelected(tagId: number): boolean {
    return this.selectedTagIds().has(tagId);
  }

  protected save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const value = this.form.getRawValue();
    const payload = {
      title: value.title,
      excerpt: value.excerpt || undefined,
      coverImageUrl: value.coverImageUrl || undefined,
      categoryId: value.categoryId,
      seriesId: value.seriesId,
      content: value.content || undefined,
      tagIds: [...this.selectedTagIds()],
    };

    this.saving.set(true);
    const id = this.articleId();
    const request = id ? this.articleApi.update(id, payload) : this.articleApi.create(payload);

    request.subscribe({
      next: (article) => {
        this.saving.set(false);
        this.article.set(article);
        if (!id) {
          this.router.navigate(['/articles', article.id, 'edit']);
        }
      },
      error: () => this.saving.set(false),
    });
  }

  protected runStatusAction(action: 'publish' | 'makePrivate' | 'trash' | 'restore'): void {
    const id = this.articleId();
    if (!id) return;

    this.actionError.set(null);
    this.articleApi[action](id).subscribe({
      next: (article) => this.article.set(article),
      error: () => this.actionError.set('That action could not be completed.'),
    });
  }
}
