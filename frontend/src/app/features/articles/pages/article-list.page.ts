import { Component, computed, inject, signal } from '@angular/core';
import { TaxonomyApi } from '../../../core/data/taxonomy.api';
import { CategoryResponse, TagResponse } from '../../../core/models/taxonomy.model';
import { Button } from '../../../shared/ui/button/button';
import { Spinner } from '../../../shared/ui/spinner/spinner';
import { ArticleCard } from '../ui/article-card';
import { ArticleApi } from '../data/article.api';
import { ArticleSummaryResponse } from '../data/article.model';

const FETCH_SIZE = 60;
const PAGE_SIZE = 12;

@Component({
  selector: 'app-article-list-page',
  standalone: true,
  imports: [ArticleCard, Button, Spinner],
  templateUrl: './article-list.page.html',
})
export class ArticleListPage {
  private readonly articleApi = inject(ArticleApi);
  private readonly taxonomyApi = inject(TaxonomyApi);

  protected readonly allArticles = signal<ArticleSummaryResponse[]>([]);
  protected readonly categories = signal<CategoryResponse[]>([]);
  protected readonly tags = signal<TagResponse[]>([]);
  protected readonly loading = signal(true);

  protected readonly selectedCategoryId = signal<number | null>(null);
  protected readonly selectedTagNames = signal<Set<string>>(new Set());
  protected readonly visibleCount = signal(PAGE_SIZE);

  protected readonly hasActiveFilters = computed(
    () => this.selectedCategoryId() !== null || this.selectedTagNames().size > 0,
  );

  protected readonly filteredArticles = computed(() => {
    const categoryId = this.selectedCategoryId();
    const tagNames = this.selectedTagNames();
    return this.allArticles().filter(
      (article) =>
        (categoryId === null || article.categoryId === categoryId) &&
        (tagNames.size === 0 || [...tagNames].every((tag) => article.tagNames.includes(tag))),
    );
  });

  protected readonly visibleArticles = computed(() => this.filteredArticles().slice(0, this.visibleCount()));
  protected readonly canLoadMore = computed(() => this.filteredArticles().length > this.visibleCount());

  constructor() {
    this.taxonomyApi.listCategories().subscribe((categories) => this.categories.set(categories));
    this.taxonomyApi.listTags().subscribe((tags) => this.tags.set(tags));

    this.loading.set(true);
    this.articleApi.listPublished(0, FETCH_SIZE).subscribe({
      next: (page) => {
        this.allArticles.set(page.content);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  protected selectCategory(categoryId: number | null): void {
    this.selectedCategoryId.set(categoryId === this.selectedCategoryId() ? null : categoryId);
    this.visibleCount.set(PAGE_SIZE);
  }

  protected toggleTag(tagName: string): void {
    this.selectedTagNames.update((current) => {
      const next = new Set(current);
      next.has(tagName) ? next.delete(tagName) : next.add(tagName);
      return next;
    });
    this.visibleCount.set(PAGE_SIZE);
  }

  protected clearFilters(): void {
    this.selectedCategoryId.set(null);
    this.selectedTagNames.set(new Set());
    this.visibleCount.set(PAGE_SIZE);
  }

  protected loadMore(): void {
    this.visibleCount.update((n) => n + PAGE_SIZE);
  }
}
