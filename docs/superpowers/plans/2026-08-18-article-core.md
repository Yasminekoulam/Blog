# Phase 2 — Article Core Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the pre-Phase-1 `Article` scaffolding with a real, RBAC-enforced Article/Series subsystem matching `ARCHITECTURE_BACKEND.md` §5.2, following Phase 1's DTO/mapper/service/`@PreAuthorize`/RFC-7807 conventions.

**Architecture:** Layered `controller → service → repository`, DTOs (records) at the boundary, small hand-written mappers, RBAC via `@PreAuthorize` at the service layer plus hand-written ownership checks (needed because ownership can't be expressed as a static role). Status transitions are explicit service methods, not a generic "set status" endpoint, so each transition can enforce its own rule and side effects (stamping `publishedAt`/`trashedAt`).

**Tech Stack:** Spring Boot 4.1 (Java 17), Spring Data JPA + Oracle 23ai, Flyway, Spring Security method security, JUnit 5 + Mockito + AssertJ, `@WebMvcTest` slices.

**Spec:** `docs/superpowers/specs/2026-08-18-article-core-design.md`

## Global Constraints

- Numeric `id` is the only lookup key in the API — no slug-based routes (spec decision #4).
- `GET /api/articles` and `GET /api/articles/{id}` (when PUBLISHED), plus `GET /api/categories` and `GET /api/tags`, must be reachable **without** authentication.
- `GET /api/articles/mine`, `POST /api/articles`, and all mutation endpoints require role `AUTHOR` (ownership additionally enforced in the service); trash/restore additionally allow `ADMIN`.
- No manual hard-delete endpoint — deletion is soft (→ TRASH) only; hard delete is the scheduled 30-day job (spec decision #8).
- `@PreAuthorize` is **not** active inside `@WebMvcTest` slices in this codebase (`SecurityConfig`'s `@EnableMethodSecurity` lives in a `@Configuration` class that slice tests don't scan — confirmed by `AuthorRequestControllerTest`, which passes an authority-less principal to an endpoint annotated `@PreAuthorize("hasRole('READER')")` and still gets 201). Consequently: **role gating is verified by service-layer unit tests** (call the method with an unauthorized actor, assert `AccessDeniedException`); **controller tests cover status codes, request wiring, and validation only**, mirroring `AuthorRequestControllerTest`/`UserControllerTest`.
- Follow existing package conventions exactly: `model`, `model.enums`, `dto` (records), `mapper` (`@Component`), `repository` (`JpaRepository`), `service` (`@Service`, constructor injection, `@Transactional` on writes), `controller` (`@RestController`, constructor injection), `exception`.

---

## Task 1: Data model — `ArticleStatus`, `Series` entity, `Article` entity rework, migration V4

**Files:**
- Create: `backend/src/main/java/com/example/blog/model/enums/ArticleStatus.java`
- Create: `backend/src/main/java/com/example/blog/model/Series.java`
- Modify: `backend/src/main/java/com/example/blog/model/Article.java` (full rewrite)
- Create: `backend/src/main/resources/db/migration/V4__article_core_phase2.sql`

**Interfaces:**
- Produces: `ArticleStatus` enum (`DRAFT`, `PRIVATE`, `PUBLISHED`, `TRASH`); `Series` entity with `getId/getTitle/getSlug/getDescription/getAuthor/getCreatedAt` (Lombok `@Getter/@Setter`); `Article` entity gains `getSlug/setSlug`, `getExcerpt/setExcerpt`, `getCoverImageUrl/setCoverImageUrl`, `getStatus/setStatus`, `getPreviousStatus/setPreviousStatus`, `isCommentsEnabled/setCommentsEnabled`, `getPublishedAt/setPublishedAt`, `getTrashedAt/setTrashedAt`, `getUpdatedAt/setUpdatedAt`, `getSeries/setSeries`; `article.published` (boolean) is **removed**.

- [ ] **Step 1: Write `ArticleStatus`**

```java
package com.example.blog.model.enums;

public enum ArticleStatus {
    DRAFT,
    PRIVATE,
    PUBLISHED,
    TRASH
}
```

- [ ] **Step 2: Write `Series` entity**

```java
package com.example.blog.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "series")
@Getter
@Setter
public class Series {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, unique = true)
    private String slug;

    @Column(length = 1000)
    private String description;

    @ManyToOne
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
```

- [ ] **Step 3: Rewrite `Article` entity**

```java
package com.example.blog.model;

import com.example.blog.model.enums.ArticleStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "articles")
@Getter
@Setter
public class Article {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, unique = true)
    private String slug;

    @Column(length = 500)
    private String excerpt;

    @Lob
    private String content;

    @Column(name = "cover_image_url")
    private String coverImageUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ArticleStatus status = ArticleStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status")
    private ArticleStatus previousStatus;

    @Column(name = "comments_enabled", nullable = false)
    private boolean commentsEnabled = true;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "trashed_at")
    private LocalDateTime trashedAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @ManyToOne
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @ManyToOne
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne
    @JoinColumn(name = "series_id")
    private Series series;

    @ManyToMany
    @JoinTable(
            name = "article_tags",
            joinColumns = @JoinColumn(name = "article_id"),
            inverseJoinColumns = @JoinColumn(name = "tag_id")
    )
    private Set<Tag> tags = new HashSet<>();
}
```

- [ ] **Step 4: Write migration `V4__article_core_phase2.sql`**

```sql
CREATE TABLE series (
    id NUMBER(19,0) GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    title VARCHAR2(255) NOT NULL,
    slug VARCHAR2(255) NOT NULL,
    description VARCHAR2(1000),
    author_id NUMBER(19,0) NOT NULL,
    created_at TIMESTAMP DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT uk_series_slug UNIQUE (slug),
    CONSTRAINT fk_series_author FOREIGN KEY (author_id) REFERENCES users (id)
);

ALTER TABLE articles DROP COLUMN published;

ALTER TABLE articles ADD slug VARCHAR2(255);
ALTER TABLE articles ADD excerpt VARCHAR2(500);
ALTER TABLE articles ADD cover_image_url VARCHAR2(1000);
ALTER TABLE articles ADD status VARCHAR2(20) DEFAULT 'DRAFT' NOT NULL;
ALTER TABLE articles ADD previous_status VARCHAR2(20);
ALTER TABLE articles ADD comments_enabled BOOLEAN DEFAULT TRUE NOT NULL;
ALTER TABLE articles ADD published_at TIMESTAMP;
ALTER TABLE articles ADD trashed_at TIMESTAMP;
ALTER TABLE articles ADD updated_at TIMESTAMP DEFAULT SYSTIMESTAMP NOT NULL;
ALTER TABLE articles ADD series_id NUMBER(19,0);

ALTER TABLE articles MODIFY (slug VARCHAR2(255) NOT NULL);
ALTER TABLE articles ADD CONSTRAINT uk_articles_slug UNIQUE (slug);
ALTER TABLE articles ADD CONSTRAINT fk_articles_series FOREIGN KEY (series_id) REFERENCES series (id) ON DELETE SET NULL;
```

- [ ] **Step 5: Verify schema/entity mapping consistency**

The dev Oracle container (`blog-oracle-db`) already has `flyway_schema_history` up to `V3`, so `V4` will apply cleanly on next boot — no manual reset needed this time (unlike the V3 fix, which was correcting an *already-applied* migration).

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=BlogApplicationTests -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS (Flyway migrates to V4, Hibernate schema validation succeeds against the new columns/types).

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/com/example/blog/model/enums/ArticleStatus.java \
        backend/src/main/java/com/example/blog/model/Series.java \
        backend/src/main/java/com/example/blog/model/Article.java \
        backend/src/main/resources/db/migration/V4__article_core_phase2.sql
git commit -m "Add Series entity and Article lifecycle fields (Phase 2 data model)"
```

---

## Task 2: `SlugGenerator` utility

**Files:**
- Create: `backend/src/main/java/com/example/blog/util/SlugGenerator.java`
- Test: `backend/src/test/java/com/example/blog/util/SlugGeneratorTest.java`

**Interfaces:**
- Produces: `SlugGenerator.generateUnique(String title, Predicate<String> exists)` → `String`, static, used by `ArticleService` and `SeriesService` in later tasks.

- [ ] **Step 1: Write the failing test**

```java
package com.example.blog.util;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SlugGeneratorTest {

    @Test
    void slugifiesLowercaseAndHyphenates() {
        String slug = SlugGenerator.generateUnique("My First Article!", s -> false);
        assertThat(slug).isEqualTo("my-first-article");
    }

    @Test
    void collapsesNonAlphanumericRuns() {
        String slug = SlugGenerator.generateUnique("  Hello,   World -- Again  ", s -> false);
        assertThat(slug).isEqualTo("hello-world-again");
    }

    @Test
    void appendsSuffixOnCollision() {
        Set<String> taken = Set.of("my-title", "my-title-2");
        String slug = SlugGenerator.generateUnique("My Title", taken::contains);
        assertThat(slug).isEqualTo("my-title-3");
    }

    @Test
    void fallsBackToDefaultWhenTitleHasNoAlphanumerics() {
        String slug = SlugGenerator.generateUnique("!!!", s -> false);
        assertThat(slug).isEqualTo("article");
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=SlugGeneratorTest`
Expected: FAIL — compilation error, `SlugGenerator` does not exist.

- [ ] **Step 3: Write `SlugGenerator`**

```java
package com.example.blog.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;

public final class SlugGenerator {

    private SlugGenerator() {
    }

    public static String generateUnique(String title, Predicate<String> exists) {
        String base = slugify(title);
        String candidate = base;
        int suffix = 2;
        while (exists.test(candidate)) {
            candidate = base + "-" + suffix++;
        }
        return candidate;
    }

    private static String slugify(String input) {
        String normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        String slug = normalized.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        return slug.isBlank() ? "article" : slug;
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=SlugGeneratorTest`
Expected: PASS, 4 tests green.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/example/blog/util/SlugGenerator.java \
        backend/src/test/java/com/example/blog/util/SlugGeneratorTest.java
git commit -m "Add SlugGenerator utility for Article/Series slugs"
```

---

## Task 3: `InvalidArticleStatusTransitionException` + error wiring

**Files:**
- Create: `backend/src/main/java/com/example/blog/exception/InvalidArticleStatusTransitionException.java`
- Modify: `backend/src/main/java/com/example/blog/exception/GlobalExceptionHandler.java:28-29`
- Test: `backend/src/test/java/com/example/blog/exception/GlobalExceptionHandlerTest.java`

**Interfaces:**
- Produces: `InvalidArticleStatusTransitionException(ArticleStatus from, ArticleStatus to)` and `InvalidArticleStatusTransitionException(String message)`, both mapped to HTTP 409 by `GlobalExceptionHandler`. Used by `ArticleService` in Tasks 9-10.

- [ ] **Step 1: Read the current `GlobalExceptionHandlerTest` to match its style**

Run: `cat backend/src/test/java/com/example/blog/exception/GlobalExceptionHandlerTest.java`

(Confirm the existing 4 tests call handler methods directly with a constructed exception and assert on the returned `ProblemDetail` — follow that pattern.)

- [ ] **Step 2: Write the failing test** — append to `GlobalExceptionHandlerTest.java`

```java
    @Test
    void handleConflictMapsInvalidArticleStatusTransitionTo409() {
        var handler = new GlobalExceptionHandler();
        var problem = handler.handleConflict(
                new InvalidArticleStatusTransitionException(ArticleStatus.TRASH, ArticleStatus.PUBLISHED));

        assertThat(problem.getStatus()).isEqualTo(409);
        assertThat(problem.getDetail()).contains("TRASH").contains("PUBLISHED");
    }
```

(Add `import com.example.blog.exception.InvalidArticleStatusTransitionException;` and `import com.example.blog.model.enums.ArticleStatus;` to the file's existing imports if not already present via wildcard.)

- [ ] **Step 3: Run test to verify it fails**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=GlobalExceptionHandlerTest`
Expected: FAIL — compilation error, `InvalidArticleStatusTransitionException` does not exist.

- [ ] **Step 4: Write `InvalidArticleStatusTransitionException`**

```java
package com.example.blog.exception;

import com.example.blog.model.enums.ArticleStatus;

public class InvalidArticleStatusTransitionException extends RuntimeException {

    public InvalidArticleStatusTransitionException(ArticleStatus from, ArticleStatus to) {
        super("Cannot transition article from " + from + " to " + to);
    }

    public InvalidArticleStatusTransitionException(String message) {
        super(message);
    }
}
```

- [ ] **Step 5: Wire it into `GlobalExceptionHandler`**

In `backend/src/main/java/com/example/blog/exception/GlobalExceptionHandler.java`, change line 28-29 from:

```java
    @ExceptionHandler({UsernameAlreadyExistsException.class, EmailAlreadyExistsException.class,
            AuthorRequestAlreadyPendingException.class, InvalidAuthorRequestStateException.class})
```

to:

```java
    @ExceptionHandler({UsernameAlreadyExistsException.class, EmailAlreadyExistsException.class,
            AuthorRequestAlreadyPendingException.class, InvalidAuthorRequestStateException.class,
            InvalidArticleStatusTransitionException.class})
```

- [ ] **Step 6: Run test to verify it passes**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=GlobalExceptionHandlerTest`
Expected: PASS, 5 tests green.

- [ ] **Step 7: Commit**

```bash
git add backend/src/main/java/com/example/blog/exception/InvalidArticleStatusTransitionException.java \
        backend/src/main/java/com/example/blog/exception/GlobalExceptionHandler.java \
        backend/src/test/java/com/example/blog/exception/GlobalExceptionHandlerTest.java
git commit -m "Add InvalidArticleStatusTransitionException mapped to 409"
```

---

## Task 4: Category and Tag read-only vertical slice (DTO + mapper + service + controller + tests)

**Files:**
- Create: `backend/src/main/java/com/example/blog/dto/CategoryResponse.java`
- Create: `backend/src/main/java/com/example/blog/dto/TagResponse.java`
- Create: `backend/src/main/java/com/example/blog/mapper/CategoryMapper.java`
- Create: `backend/src/main/java/com/example/blog/mapper/TagMapper.java`
- Create: `backend/src/main/java/com/example/blog/service/CategoryService.java`
- Create: `backend/src/main/java/com/example/blog/service/TagService.java`
- Create: `backend/src/main/java/com/example/blog/controller/CategoryController.java`
- Create: `backend/src/main/java/com/example/blog/controller/TagController.java`
- Modify: `backend/src/main/java/com/example/blog/security/SecurityConfig.java:42-45`
- Test: `backend/src/test/java/com/example/blog/controller/CategoryControllerTest.java`
- Test: `backend/src/test/java/com/example/blog/controller/TagControllerTest.java`

**Interfaces:**
- Produces: `GET /api/categories` → `List<CategoryResponse>`; `GET /api/tags` → `List<TagResponse>`. Both public (no auth).

- [ ] **Step 1: Write the DTOs**

```java
// backend/src/main/java/com/example/blog/dto/CategoryResponse.java
package com.example.blog.dto;

public record CategoryResponse(Long id, String name) {
}
```

```java
// backend/src/main/java/com/example/blog/dto/TagResponse.java
package com.example.blog.dto;

public record TagResponse(Long id, String name) {
}
```

- [ ] **Step 2: Write the mappers**

```java
// backend/src/main/java/com/example/blog/mapper/CategoryMapper.java
package com.example.blog.mapper;

import com.example.blog.dto.CategoryResponse;
import com.example.blog.model.Category;
import org.springframework.stereotype.Component;

@Component
public class CategoryMapper {

    public CategoryResponse toResponse(Category category) {
        return new CategoryResponse(category.getId(), category.getName());
    }
}
```

```java
// backend/src/main/java/com/example/blog/mapper/TagMapper.java
package com.example.blog.mapper;

import com.example.blog.dto.TagResponse;
import com.example.blog.model.Tag;
import org.springframework.stereotype.Component;

@Component
public class TagMapper {

    public TagResponse toResponse(Tag tag) {
        return new TagResponse(tag.getId(), tag.getName());
    }
}
```

- [ ] **Step 3: Write the services**

```java
// backend/src/main/java/com/example/blog/service/CategoryService.java
package com.example.blog.service;

import com.example.blog.dto.CategoryResponse;
import com.example.blog.mapper.CategoryMapper;
import com.example.blog.repository.CategoryRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final CategoryMapper categoryMapper;

    public CategoryService(CategoryRepository categoryRepository, CategoryMapper categoryMapper) {
        this.categoryRepository = categoryRepository;
        this.categoryMapper = categoryMapper;
    }

    public List<CategoryResponse> listAll() {
        return categoryRepository.findAll().stream()
                .map(categoryMapper::toResponse)
                .toList();
    }
}
```

```java
// backend/src/main/java/com/example/blog/service/TagService.java
package com.example.blog.service;

import com.example.blog.dto.TagResponse;
import com.example.blog.mapper.TagMapper;
import com.example.blog.repository.TagRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TagService {

    private final TagRepository tagRepository;
    private final TagMapper tagMapper;

    public TagService(TagRepository tagRepository, TagMapper tagMapper) {
        this.tagRepository = tagRepository;
        this.tagMapper = tagMapper;
    }

    public List<TagResponse> listAll() {
        return tagRepository.findAll().stream()
                .map(tagMapper::toResponse)
                .toList();
    }
}
```

- [ ] **Step 4: Write the controllers**

```java
// backend/src/main/java/com/example/blog/controller/CategoryController.java
package com.example.blog.controller;

import com.example.blog.dto.CategoryResponse;
import com.example.blog.service.CategoryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public List<CategoryResponse> listAll() {
        return categoryService.listAll();
    }
}
```

```java
// backend/src/main/java/com/example/blog/controller/TagController.java
package com.example.blog.controller;

import com.example.blog.dto.TagResponse;
import com.example.blog.service.TagService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tags")
public class TagController {

    private final TagService tagService;

    public TagController(TagService tagService) {
        this.tagService = tagService;
    }

    @GetMapping
    public List<TagResponse> listAll() {
        return tagService.listAll();
    }
}
```

- [ ] **Step 5: Write the controller tests**

```java
// backend/src/test/java/com/example/blog/controller/CategoryControllerTest.java
package com.example.blog.controller;

import com.example.blog.dto.CategoryResponse;
import com.example.blog.security.JwtAuthenticationFilter;
import com.example.blog.service.CategoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CategoryController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class CategoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CategoryService categoryService;

    @Test
    void listAllReturnsCategories() throws Exception {
        when(categoryService.listAll()).thenReturn(List.of(new CategoryResponse(1L, "Travel")));

        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Travel"));
    }
}
```

```java
// backend/src/test/java/com/example/blog/controller/TagControllerTest.java
package com.example.blog.controller;

import com.example.blog.dto.TagResponse;
import com.example.blog.security.JwtAuthenticationFilter;
import com.example.blog.service.TagService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = TagController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class TagControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TagService tagService;

    @Test
    void listAllReturnsTags() throws Exception {
        when(tagService.listAll()).thenReturn(List.of(new TagResponse(1L, "oracle")));

        mockMvc.perform(get("/api/tags"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("oracle"));
    }
}
```

- [ ] **Step 6: Open `SecurityConfig.java` and add the public routes**

In `backend/src/main/java/com/example/blog/security/SecurityConfig.java`, the current `authorizeHttpRequests` block (lines 42-45) reads:

```java
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .anyRequest().authenticated())
```

Replace with (adds category/tag public GET, and article public GET rules used by Task 11 — adding them now so this file changes once, not twice):

```java
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/categories", "/api/tags").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/articles/mine").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/articles", "/api/articles/*").permitAll()
                        .anyRequest().authenticated())
```

Add `import org.springframework.http.HttpMethod;` to the file's imports.

(Note: `/api/articles/mine` is listed *before* the `/api/articles/*` wildcard — Spring evaluates `authorizeHttpRequests` rules in declaration order, first match wins, so this ensures `/mine` requires authentication at the filter-chain level rather than falling through to the wildcard `permitAll`.)

- [ ] **Step 7: Run the new tests**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=CategoryControllerTest,TagControllerTest`
Expected: PASS, 2 tests green.

- [ ] **Step 8: Run the full suite to confirm `SecurityConfig` change didn't break Phase 1**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test`
Expected: PASS, all tests green (Phase 1 tests use `addFilters = false` so they don't exercise `SecurityConfig` directly, but `BlogApplicationTests.contextLoads` will catch a malformed config).

- [ ] **Step 9: Commit**

```bash
git add backend/src/main/java/com/example/blog/dto/CategoryResponse.java \
        backend/src/main/java/com/example/blog/dto/TagResponse.java \
        backend/src/main/java/com/example/blog/mapper/CategoryMapper.java \
        backend/src/main/java/com/example/blog/mapper/TagMapper.java \
        backend/src/main/java/com/example/blog/service/CategoryService.java \
        backend/src/main/java/com/example/blog/service/TagService.java \
        backend/src/main/java/com/example/blog/controller/CategoryController.java \
        backend/src/main/java/com/example/blog/controller/TagController.java \
        backend/src/main/java/com/example/blog/security/SecurityConfig.java \
        backend/src/test/java/com/example/blog/controller/CategoryControllerTest.java \
        backend/src/test/java/com/example/blog/controller/TagControllerTest.java
git commit -m "Add read-only Category and Tag endpoints; open public Article/Category/Tag routes"
```

- [ ] **Step 10: Push to yasmine**

```bash
git push origin yasmine
```

---

## Task 5: Series DTOs, mapper, repository, service, tests

**Files:**
- Create: `backend/src/main/java/com/example/blog/dto/SeriesCreateRequest.java`
- Create: `backend/src/main/java/com/example/blog/dto/SeriesUpdateRequest.java`
- Create: `backend/src/main/java/com/example/blog/dto/SeriesResponse.java`
- Create: `backend/src/main/java/com/example/blog/mapper/SeriesMapper.java`
- Create: `backend/src/main/java/com/example/blog/repository/SeriesRepository.java`
- Create: `backend/src/main/java/com/example/blog/service/SeriesService.java`
- Test: `backend/src/test/java/com/example/blog/service/SeriesServiceTest.java`

**Interfaces:**
- Consumes: `SlugGenerator.generateUnique(String, Predicate<String>)` (Task 2), `ResourceNotFoundException` (existing).
- Produces: `SeriesService.create(String username, SeriesCreateRequest)`, `.listMine(String username, Pageable)`, `.getById(Long id, String username)`, `.update(Long id, String username, SeriesUpdateRequest)`, `.delete(Long id, String username)` — all returning/consuming `SeriesResponse`. Used by `SeriesController` in Task 6.

- [ ] **Step 1: Write the DTOs**

```java
// backend/src/main/java/com/example/blog/dto/SeriesCreateRequest.java
package com.example.blog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SeriesCreateRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 1000) String description) {
}
```

```java
// backend/src/main/java/com/example/blog/dto/SeriesUpdateRequest.java
package com.example.blog.dto;

import jakarta.validation.constraints.Size;

public record SeriesUpdateRequest(
        @Size(max = 255) String title,
        @Size(max = 1000) String description) {
}
```

```java
// backend/src/main/java/com/example/blog/dto/SeriesResponse.java
package com.example.blog.dto;

import java.time.LocalDateTime;

public record SeriesResponse(
        Long id,
        String title,
        String slug,
        String description,
        Long authorId,
        LocalDateTime createdAt) {
}
```

- [ ] **Step 2: Write `SeriesMapper`**

```java
package com.example.blog.mapper;

import com.example.blog.dto.SeriesResponse;
import com.example.blog.model.Series;
import org.springframework.stereotype.Component;

@Component
public class SeriesMapper {

    public SeriesResponse toResponse(Series series) {
        return new SeriesResponse(
                series.getId(),
                series.getTitle(),
                series.getSlug(),
                series.getDescription(),
                series.getAuthor().getId(),
                series.getCreatedAt());
    }
}
```

- [ ] **Step 3: Write `SeriesRepository`**

```java
package com.example.blog.repository;

import com.example.blog.model.Series;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeriesRepository extends JpaRepository<Series, Long> {

    Page<Series> findByAuthorId(Long authorId, Pageable pageable);

    boolean existsBySlug(String slug);
}
```

- [ ] **Step 4: Write the failing test** — `SeriesServiceTest.java`

```java
package com.example.blog.service;

import com.example.blog.dto.SeriesCreateRequest;
import com.example.blog.dto.SeriesUpdateRequest;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.SeriesMapper;
import com.example.blog.model.Series;
import com.example.blog.model.User;
import com.example.blog.repository.SeriesRepository;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SeriesServiceTest {

    @Mock private SeriesRepository seriesRepository;
    @Mock private UserRepository userRepository;
    @Mock private SeriesMapper seriesMapper;

    private SeriesService service;

    @BeforeEach
    void setUp() {
        service = new SeriesService(seriesRepository, userRepository, seriesMapper);
    }

    @Test
    void createGeneratesSlugAndSavesOwnedByCaller() {
        User author = new User();
        author.setId(1L);
        author.setUsername("alice");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(author));
        when(seriesRepository.existsBySlug("chapters-of-my-life")).thenReturn(false);
        when(seriesMapper.toResponse(any())).thenReturn(null);

        service.create("alice", new SeriesCreateRequest("Chapters of My Life", "desc"));

        verify(seriesRepository).save(argThat(series ->
                series.getSlug().equals("chapters-of-my-life")
                        && series.getAuthor() == author
                        && series.getTitle().equals("Chapters of My Life")));
    }

    @Test
    void getByIdRejectsNonOwnerNonAdmin() {
        User owner = new User();
        owner.setId(1L);
        User stranger = new User();
        stranger.setId(2L);
        stranger.setUsername("mallory");
        Series series = new Series();
        series.setId(5L);
        series.setAuthor(owner);
        when(seriesRepository.findById(5L)).thenReturn(Optional.of(series));
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));

        assertThatThrownBy(() -> service.getById(5L, "mallory"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void updateRejectsNonOwner() {
        User owner = new User();
        owner.setId(1L);
        User stranger = new User();
        stranger.setId(2L);
        stranger.setUsername("mallory");
        Series series = new Series();
        series.setId(5L);
        series.setAuthor(owner);
        when(seriesRepository.findById(5L)).thenReturn(Optional.of(series));
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));

        assertThatThrownBy(() -> service.update(5L, "mallory", new SeriesUpdateRequest("New title", null)))
                .isInstanceOf(AccessDeniedException.class);
        verify(seriesRepository, never()).save(any());
    }

    @Test
    void updateAppliesOnlyNonNullFields() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Series series = new Series();
        series.setId(5L);
        series.setAuthor(owner);
        series.setTitle("Old title");
        series.setDescription("Old desc");
        when(seriesRepository.findById(5L)).thenReturn(Optional.of(series));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(seriesMapper.toResponse(any())).thenReturn(null);

        service.update(5L, "alice", new SeriesUpdateRequest("New title", null));

        assertThat(series.getTitle()).isEqualTo("New title");
        assertThat(series.getDescription()).isEqualTo("Old desc");
    }

    @Test
    void deleteRejectsNonOwner() {
        User owner = new User();
        owner.setId(1L);
        User stranger = new User();
        stranger.setId(2L);
        stranger.setUsername("mallory");
        Series series = new Series();
        series.setId(5L);
        series.setAuthor(owner);
        when(seriesRepository.findById(5L)).thenReturn(Optional.of(series));
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));

        assertThatThrownBy(() -> service.delete(5L, "mallory"))
                .isInstanceOf(AccessDeniedException.class);
        verify(seriesRepository, never()).delete(any());
    }

    @Test
    void deleteRejectsUnknownSeries() {
        when(seriesRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(99L, "alice"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
```

- [ ] **Step 5: Run test to verify it fails**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=SeriesServiceTest`
Expected: FAIL — compilation error, `SeriesService` does not exist.

- [ ] **Step 6: Write `SeriesService`**

```java
package com.example.blog.service;

import com.example.blog.dto.SeriesCreateRequest;
import com.example.blog.dto.SeriesResponse;
import com.example.blog.dto.SeriesUpdateRequest;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.SeriesMapper;
import com.example.blog.model.Series;
import com.example.blog.model.User;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.SeriesRepository;
import com.example.blog.repository.UserRepository;
import com.example.blog.util.SlugGenerator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SeriesService {

    private final SeriesRepository seriesRepository;
    private final UserRepository userRepository;
    private final SeriesMapper seriesMapper;

    public SeriesService(SeriesRepository seriesRepository, UserRepository userRepository, SeriesMapper seriesMapper) {
        this.seriesRepository = seriesRepository;
        this.userRepository = userRepository;
        this.seriesMapper = seriesMapper;
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR')")
    public SeriesResponse create(String username, SeriesCreateRequest request) {
        User author = findUserOrThrow(username);

        Series series = new Series();
        series.setTitle(request.title());
        series.setDescription(request.description());
        series.setAuthor(author);
        series.setSlug(SlugGenerator.generateUnique(request.title(), seriesRepository::existsBySlug));

        seriesRepository.save(series);
        return seriesMapper.toResponse(series);
    }

    @PreAuthorize("hasRole('AUTHOR')")
    public Page<SeriesResponse> listMine(String username, Pageable pageable) {
        User author = findUserOrThrow(username);
        return seriesRepository.findByAuthorId(author.getId(), pageable)
                .map(seriesMapper::toResponse);
    }

    @PreAuthorize("hasRole('AUTHOR') or hasRole('ADMIN')")
    public SeriesResponse getById(Long id, String username) {
        Series series = findSeriesOrThrow(id);
        requireOwnerOrAdmin(series, findUserOrThrow(username));
        return seriesMapper.toResponse(series);
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR')")
    public SeriesResponse update(Long id, String username, SeriesUpdateRequest request) {
        Series series = findSeriesOrThrow(id);
        requireOwner(series, findUserOrThrow(username));

        if (request.title() != null) {
            series.setTitle(request.title());
        }
        if (request.description() != null) {
            series.setDescription(request.description());
        }

        seriesRepository.save(series);
        return seriesMapper.toResponse(series);
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR')")
    public void delete(Long id, String username) {
        Series series = findSeriesOrThrow(id);
        requireOwner(series, findUserOrThrow(username));
        seriesRepository.delete(series);
    }

    private void requireOwner(Series series, User requester) {
        if (!series.getAuthor().getId().equals(requester.getId())) {
            throw new AccessDeniedException("You do not own this series");
        }
    }

    private void requireOwnerOrAdmin(Series series, User requester) {
        if (requester.getRole() != Role.ADMIN && !series.getAuthor().getId().equals(requester.getId())) {
            throw new AccessDeniedException("You do not own this series");
        }
    }

    private User findUserOrThrow(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    private Series findSeriesOrThrow(Long id) {
        return seriesRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Series not found: " + id));
    }
}
```

- [ ] **Step 7: Run test to verify it passes**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=SeriesServiceTest`
Expected: PASS, 6 tests green.

- [ ] **Step 8: Commit**

```bash
git add backend/src/main/java/com/example/blog/dto/SeriesCreateRequest.java \
        backend/src/main/java/com/example/blog/dto/SeriesUpdateRequest.java \
        backend/src/main/java/com/example/blog/dto/SeriesResponse.java \
        backend/src/main/java/com/example/blog/mapper/SeriesMapper.java \
        backend/src/main/java/com/example/blog/repository/SeriesRepository.java \
        backend/src/main/java/com/example/blog/service/SeriesService.java \
        backend/src/test/java/com/example/blog/service/SeriesServiceTest.java
git commit -m "Add SeriesService: create, list, get, update, delete with ownership checks"
```

---

## Task 6: `SeriesController` + tests, push

**Files:**
- Create: `backend/src/main/java/com/example/blog/controller/SeriesController.java`
- Test: `backend/src/test/java/com/example/blog/controller/SeriesControllerTest.java`

**Interfaces:**
- Consumes: `SeriesService` (Task 5).
- Produces: `POST /api/series`, `GET /api/series/mine`, `GET /api/series/{id}`, `PATCH /api/series/{id}`, `DELETE /api/series/{id}`.

- [ ] **Step 1: Write `SeriesController`**

```java
package com.example.blog.controller;

import com.example.blog.dto.SeriesCreateRequest;
import com.example.blog.dto.SeriesResponse;
import com.example.blog.dto.SeriesUpdateRequest;
import com.example.blog.service.SeriesService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/series")
public class SeriesController {

    private final SeriesService seriesService;

    public SeriesController(SeriesService seriesService) {
        this.seriesService = seriesService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SeriesResponse create(Authentication authentication, @Valid @RequestBody SeriesCreateRequest request) {
        return seriesService.create(authentication.getName(), request);
    }

    @GetMapping("/mine")
    public Page<SeriesResponse> listMine(Authentication authentication, Pageable pageable) {
        return seriesService.listMine(authentication.getName(), pageable);
    }

    @GetMapping("/{id}")
    public SeriesResponse getById(@PathVariable Long id, Authentication authentication) {
        return seriesService.getById(id, authentication.getName());
    }

    @PatchMapping("/{id}")
    public SeriesResponse update(
            @PathVariable Long id,
            Authentication authentication,
            @Valid @RequestBody SeriesUpdateRequest request) {
        return seriesService.update(id, authentication.getName(), request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication authentication) {
        seriesService.delete(id, authentication.getName());
    }
}
```

- [ ] **Step 2: Write `SeriesControllerTest`**

```java
package com.example.blog.controller;

import com.example.blog.dto.SeriesCreateRequest;
import com.example.blog.dto.SeriesResponse;
import com.example.blog.dto.SeriesUpdateRequest;
import com.example.blog.security.JwtAuthenticationFilter;
import com.example.blog.service.SeriesService;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = SeriesController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class SeriesControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private SeriesService seriesService;

    @Test
    void createReturns201() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(seriesService.create(eq("alice"), any())).thenReturn(
                new SeriesResponse(1L, "Chapters", "chapters", "desc", 1L, LocalDateTime.now()));

        mockMvc.perform(post("/api/series")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new SeriesCreateRequest("Chapters", "desc"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("chapters"));
    }

    @Test
    void createRejectsBlankTitle() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(post("/api/series")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new SeriesCreateRequest("", null))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listMineReturnsPage() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        Page<SeriesResponse> page = new PageImpl<>(List.of(
                new SeriesResponse(1L, "Chapters", "chapters", "desc", 1L, LocalDateTime.now())));
        when(seriesService.listMine(eq("alice"), any())).thenReturn(page);

        mockMvc.perform(get("/api/series/mine").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].slug").value("chapters"));
    }

    @Test
    void getByIdReturnsSeries() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(seriesService.getById(1L, "alice")).thenReturn(
                new SeriesResponse(1L, "Chapters", "chapters", "desc", 1L, LocalDateTime.now()));

        mockMvc.perform(get("/api/series/1").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Chapters"));
    }

    @Test
    void updateReturnsUpdatedSeries() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(seriesService.update(eq(1L), eq("alice"), any())).thenReturn(
                new SeriesResponse(1L, "New title", "chapters", "desc", 1L, LocalDateTime.now()));

        mockMvc.perform(patch("/api/series/1")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new SeriesUpdateRequest("New title", null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New title"));
    }

    @Test
    void deleteReturns204() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(delete("/api/series/1").principal(authentication))
                .andExpect(status().isNoContent());
    }
}
```

- [ ] **Step 3: Run tests**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=SeriesControllerTest`
Expected: PASS, 6 tests green.

- [ ] **Step 4: Run full suite**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test`
Expected: PASS, all tests green.

- [ ] **Step 5: Commit and push**

```bash
git add backend/src/main/java/com/example/blog/controller/SeriesController.java \
        backend/src/test/java/com/example/blog/controller/SeriesControllerTest.java
git commit -m "Add SeriesController: create, list mine, get, update, delete"
git push origin yasmine
```

---

## Task 7: Article DTOs, mapper, repository query methods

**Files:**
- Create: `backend/src/main/java/com/example/blog/dto/ArticleCreateRequest.java`
- Create: `backend/src/main/java/com/example/blog/dto/ArticleUpdateRequest.java`
- Create: `backend/src/main/java/com/example/blog/dto/ArticleResponse.java`
- Create: `backend/src/main/java/com/example/blog/dto/ArticleSummaryResponse.java`
- Create: `backend/src/main/java/com/example/blog/mapper/ArticleMapper.java`
- Test: `backend/src/test/java/com/example/blog/mapper/ArticleMapperTest.java`
- Modify: `backend/src/main/java/com/example/blog/repository/ArticleRepository.java` (full rewrite)

**Interfaces:**
- Produces: `ArticleMapper.toResponse(Article)` → `ArticleResponse`, `.toSummary(Article)` → `ArticleSummaryResponse`. `ArticleRepository.findByStatus(ArticleStatus, Pageable)`, `.findByAuthorId(Long, Pageable)`, `.findByStatusAndTrashedAtBefore(ArticleStatus, LocalDateTime)`, `.existsBySlug(String)`. Used by `ArticleService` in Tasks 8-9.

- [ ] **Step 1: Write the DTOs**

```java
// backend/src/main/java/com/example/blog/dto/ArticleCreateRequest.java
package com.example.blog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record ArticleCreateRequest(
        @NotBlank @Size(max = 255) String title,
        String content,
        @Size(max = 500) String excerpt,
        String coverImageUrl,
        Long categoryId,
        Set<Long> tagIds,
        Long seriesId) {
}
```

```java
// backend/src/main/java/com/example/blog/dto/ArticleUpdateRequest.java
package com.example.blog.dto;

import jakarta.validation.constraints.Size;

import java.util.Set;

public record ArticleUpdateRequest(
        @Size(max = 255) String title,
        String content,
        @Size(max = 500) String excerpt,
        String coverImageUrl,
        Long categoryId,
        Set<Long> tagIds,
        Long seriesId,
        Boolean commentsEnabled) {
}
```

```java
// backend/src/main/java/com/example/blog/dto/ArticleResponse.java
package com.example.blog.dto;

import com.example.blog.model.enums.ArticleStatus;

import java.time.LocalDateTime;
import java.util.Set;

public record ArticleResponse(
        Long id,
        String title,
        String slug,
        String excerpt,
        String content,
        String coverImageUrl,
        ArticleStatus status,
        boolean commentsEnabled,
        Long authorId,
        String authorUsername,
        Long categoryId,
        String categoryName,
        Set<String> tagNames,
        Long seriesId,
        LocalDateTime publishedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
```

```java
// backend/src/main/java/com/example/blog/dto/ArticleSummaryResponse.java
package com.example.blog.dto;

import com.example.blog.model.enums.ArticleStatus;

import java.time.LocalDateTime;
import java.util.Set;

public record ArticleSummaryResponse(
        Long id,
        String title,
        String slug,
        String excerpt,
        String coverImageUrl,
        ArticleStatus status,
        Long authorId,
        String authorUsername,
        Long categoryId,
        String categoryName,
        Set<String> tagNames,
        Long seriesId,
        LocalDateTime publishedAt,
        LocalDateTime createdAt) {
}
```

- [ ] **Step 2: Write the failing mapper test** — `ArticleMapperTest.java`

```java
package com.example.blog.mapper;

import com.example.blog.model.Article;
import com.example.blog.model.Category;
import com.example.blog.model.Series;
import com.example.blog.model.Tag;
import com.example.blog.model.User;
import com.example.blog.model.enums.ArticleStatus;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ArticleMapperTest {

    private final ArticleMapper mapper = new ArticleMapper();

    @Test
    void toResponseIncludesFullContentAndRelations() {
        Article article = buildArticle();

        var response = mapper.toResponse(article);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.content()).isEqualTo("full body");
        assertThat(response.authorUsername()).isEqualTo("alice");
        assertThat(response.categoryName()).isEqualTo("Travel");
        assertThat(response.tagNames()).containsExactly("oracle");
        assertThat(response.seriesId()).isEqualTo(9L);
        assertThat(response.status()).isEqualTo(ArticleStatus.PUBLISHED);
    }

    @Test
    void toSummaryOmitsContent() {
        Article article = buildArticle();

        var summary = mapper.toSummary(article);

        assertThat(summary.id()).isEqualTo(1L);
        assertThat(summary.excerpt()).isEqualTo("short excerpt");
        assertThat(summary.authorUsername()).isEqualTo("alice");
    }

    @Test
    void handlesNullCategoryAndSeries() {
        Article article = buildArticle();
        article.setCategory(null);
        article.setSeries(null);

        var response = mapper.toResponse(article);

        assertThat(response.categoryId()).isNull();
        assertThat(response.categoryName()).isNull();
        assertThat(response.seriesId()).isNull();
    }

    private Article buildArticle() {
        User author = new User();
        author.setId(2L);
        author.setUsername("alice");

        Category category = new Category();
        category.setId(3L);
        category.setName("Travel");

        Tag tag = new Tag();
        tag.setId(4L);
        tag.setName("oracle");

        Series series = new Series();
        series.setId(9L);

        Article article = new Article();
        article.setId(1L);
        article.setTitle("My Title");
        article.setSlug("my-title");
        article.setExcerpt("short excerpt");
        article.setContent("full body");
        article.setStatus(ArticleStatus.PUBLISHED);
        article.setAuthor(author);
        article.setCategory(category);
        article.setTags(Set.of(tag));
        article.setSeries(series);
        return article;
    }
}
```

- [ ] **Step 3: Run test to verify it fails**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=ArticleMapperTest`
Expected: FAIL — compilation error, `ArticleMapper` does not exist.

- [ ] **Step 4: Write `ArticleMapper`**

```java
package com.example.blog.mapper;

import com.example.blog.dto.ArticleResponse;
import com.example.blog.dto.ArticleSummaryResponse;
import com.example.blog.model.Article;
import com.example.blog.model.Category;
import com.example.blog.model.Series;
import com.example.blog.model.Tag;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ArticleMapper {

    public ArticleResponse toResponse(Article article) {
        return new ArticleResponse(
                article.getId(),
                article.getTitle(),
                article.getSlug(),
                article.getExcerpt(),
                article.getContent(),
                article.getCoverImageUrl(),
                article.getStatus(),
                article.isCommentsEnabled(),
                article.getAuthor().getId(),
                article.getAuthor().getUsername(),
                categoryId(article.getCategory()),
                categoryName(article.getCategory()),
                tagNames(article),
                seriesId(article.getSeries()),
                article.getPublishedAt(),
                article.getCreatedAt(),
                article.getUpdatedAt());
    }

    public ArticleSummaryResponse toSummary(Article article) {
        return new ArticleSummaryResponse(
                article.getId(),
                article.getTitle(),
                article.getSlug(),
                article.getExcerpt(),
                article.getCoverImageUrl(),
                article.getStatus(),
                article.getAuthor().getId(),
                article.getAuthor().getUsername(),
                categoryId(article.getCategory()),
                categoryName(article.getCategory()),
                tagNames(article),
                seriesId(article.getSeries()),
                article.getPublishedAt(),
                article.getCreatedAt());
    }

    private Long categoryId(Category category) {
        return category == null ? null : category.getId();
    }

    private String categoryName(Category category) {
        return category == null ? null : category.getName();
    }

    private Long seriesId(Series series) {
        return series == null ? null : series.getId();
    }

    private Set<String> tagNames(Article article) {
        return article.getTags().stream().map(Tag::getName).collect(Collectors.toSet());
    }
}
```

- [ ] **Step 5: Run test to verify it passes**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=ArticleMapperTest`
Expected: PASS, 3 tests green.

- [ ] **Step 6: Rewrite `ArticleRepository`**

```java
package com.example.blog.repository;

import com.example.blog.model.Article;
import com.example.blog.model.enums.ArticleStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface ArticleRepository extends JpaRepository<Article, Long> {

    Page<Article> findByStatus(ArticleStatus status, Pageable pageable);

    Page<Article> findByAuthorId(Long authorId, Pageable pageable);

    List<Article> findByStatusAndTrashedAtBefore(ArticleStatus status, LocalDateTime cutoff);

    boolean existsBySlug(String slug);
}
```

- [ ] **Step 7: Run full suite (repository has no logic of its own — Spring Data derives the queries; correctness is proven when `ArticleService` tests in Task 8-9 exercise it, and by the full-context load)**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test`
Expected: PASS, all tests green (note: `ArticleController`/`ArticleService` still reference the *old* API at this point in the plan — see Task 8, which replaces them together).

- [ ] **Step 8: Commit**

```bash
git add backend/src/main/java/com/example/blog/dto/ArticleCreateRequest.java \
        backend/src/main/java/com/example/blog/dto/ArticleUpdateRequest.java \
        backend/src/main/java/com/example/blog/dto/ArticleResponse.java \
        backend/src/main/java/com/example/blog/dto/ArticleSummaryResponse.java \
        backend/src/main/java/com/example/blog/mapper/ArticleMapper.java \
        backend/src/test/java/com/example/blog/mapper/ArticleMapperTest.java \
        backend/src/main/java/com/example/blog/repository/ArticleRepository.java
git commit -m "Add Article DTOs, ArticleMapper, and paginated ArticleRepository queries"
```

**Note for the next task's implementer:** after this commit, `ArticleService.java` and `ArticleController.java` will fail to compile (they call `articleRepository.findAll()` etc. against a repository whose shape hasn't changed enough to break them yet — `findAll`/`findById`/`save`/`deleteById` still exist via `JpaRepository`). They still compile fine; they just don't use any of the new columns yet. Task 8 replaces them.

---

## Task 8: `ArticleService` — read and create

**Files:**
- Modify: `backend/src/main/java/com/example/blog/service/ArticleService.java` (full rewrite)
- Test: `backend/src/test/java/com/example/blog/service/ArticleServiceTest.java`

**Interfaces:**
- Consumes: `ArticleRepository` (Task 7), `ArticleMapper` (Task 7), `SlugGenerator` (Task 2), `CategoryRepository`/`TagRepository`/`SeriesRepository` (existing/Task 5), `ResourceNotFoundException`, `InvalidArticleStatusTransitionException` (Task 3).
- Produces: `ArticleService.listPublished(Pageable)`, `.listMine(String username, Pageable)`, `.getById(Long id, Authentication authentication)`, `.create(String username, ArticleCreateRequest)`. (Update/publish/makePrivate/trash/restore added in Task 9 — same file, same test file, extended there.)

- [ ] **Step 1: Write the failing test** — `ArticleServiceTest.java` (this task's subset; Task 9 appends more `@Test` methods to the same class)

```java
package com.example.blog.service;

import com.example.blog.dto.ArticleCreateRequest;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.model.Article;
import com.example.blog.model.Category;
import com.example.blog.model.User;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.CategoryRepository;
import com.example.blog.repository.SeriesRepository;
import com.example.blog.repository.TagRepository;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ArticleServiceTest {

    @Mock private ArticleRepository articleRepository;
    @Mock private UserRepository userRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private TagRepository tagRepository;
    @Mock private SeriesRepository seriesRepository;
    @Mock private ArticleMapper articleMapper;

    private ArticleService service;

    @BeforeEach
    void setUp() {
        service = new ArticleService(
                articleRepository, userRepository, categoryRepository, tagRepository, seriesRepository, articleMapper);
    }

    @Test
    void listPublishedDelegatesToRepositoryWithPublishedStatus() {
        Page<Article> page = new PageImpl<>(List.of(new Article()));
        when(articleRepository.findByStatus(eq(ArticleStatus.PUBLISHED), any())).thenReturn(page);
        when(articleMapper.toSummary(any())).thenReturn(null);

        service.listPublished(PageRequest.of(0, 10));

        verify(articleRepository).findByStatus(ArticleStatus.PUBLISHED, PageRequest.of(0, 10));
    }

    @Test
    void createGeneratesSlugAndAssignsCallerAsAuthor() {
        User author = new User();
        author.setId(1L);
        author.setUsername("alice");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(author));
        when(articleRepository.existsBySlug("hello-world")).thenReturn(false);
        when(articleMapper.toResponse(any())).thenReturn(null);

        service.create("alice", new ArticleCreateRequest("Hello World", "body", null, null, null, null, null));

        verify(articleRepository).save(argThat(article ->
                article.getSlug().equals("hello-world")
                        && article.getAuthor() == author
                        && article.getStatus() == ArticleStatus.DRAFT));
    }

    @Test
    void createAttachesCategoryWhenProvided() {
        User author = new User();
        author.setId(1L);
        author.setUsername("alice");
        Category category = new Category();
        category.setId(7L);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(author));
        when(categoryRepository.findById(7L)).thenReturn(Optional.of(category));
        when(articleRepository.existsBySlug(any())).thenReturn(false);
        when(articleMapper.toResponse(any())).thenReturn(null);

        service.create("alice", new ArticleCreateRequest("Title", null, null, null, 7L, null, null));

        verify(articleRepository).save(argThat(article -> article.getCategory() == category));
    }

    @Test
    void createRejectsUnknownCategory() {
        User author = new User();
        author.setId(1L);
        author.setUsername("alice");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(author));
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(
                "alice", new ArticleCreateRequest("Title", null, null, null, 99L, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(articleRepository, never()).save(any());
    }

    @Test
    void getByIdReturnsPublishedArticleToAnonymousCaller() {
        Article article = new Article();
        article.setId(1L);
        article.setStatus(ArticleStatus.PUBLISHED);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(articleMapper.toResponse(article)).thenReturn(null);
        Authentication anonymous = new AnonymousAuthenticationToken(
                "key", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")));

        service.getById(1L, anonymous);

        verify(articleMapper).toResponse(article);
    }

    @Test
    void getByIdHidesDraftFromAnonymousCaller() {
        Article article = new Article();
        article.setId(1L);
        article.setStatus(ArticleStatus.DRAFT);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        Authentication anonymous = new AnonymousAuthenticationToken(
                "key", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")));

        assertThatThrownBy(() -> service.getById(1L, anonymous))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getByIdHidesDraftFromNonOwner() {
        User owner = new User();
        owner.setId(1L);
        User stranger = new User();
        stranger.setId(2L);
        stranger.setUsername("mallory");
        stranger.setRole(Role.AUTHOR);
        Article article = new Article();
        article.setId(1L);
        article.setStatus(ArticleStatus.DRAFT);
        article.setAuthor(owner);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));
        Authentication authentication = new UsernamePasswordAuthenticationToken("mallory", null, List.of());

        assertThatThrownBy(() -> service.getById(1L, authentication))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getByIdShowsDraftToOwner() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        owner.setRole(Role.AUTHOR);
        Article article = new Article();
        article.setId(1L);
        article.setStatus(ArticleStatus.DRAFT);
        article.setAuthor(owner);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(articleMapper.toResponse(article)).thenReturn(null);
        Authentication authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        service.getById(1L, authentication);

        verify(articleMapper).toResponse(article);
    }

    @Test
    void getByIdShowsDraftToAdmin() {
        User owner = new User();
        owner.setId(1L);
        User admin = new User();
        admin.setId(2L);
        admin.setUsername("root");
        admin.setRole(Role.ADMIN);
        Article article = new Article();
        article.setId(1L);
        article.setStatus(ArticleStatus.DRAFT);
        article.setAuthor(owner);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("root")).thenReturn(Optional.of(admin));
        when(articleMapper.toResponse(article)).thenReturn(null);
        Authentication authentication = new UsernamePasswordAuthenticationToken("root", null, List.of());

        service.getById(1L, authentication);

        verify(articleMapper).toResponse(article);
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=ArticleServiceTest`
Expected: FAIL — old `ArticleService` constructor/method signatures don't match.

- [ ] **Step 3: Rewrite `ArticleService`** (read/create subset — Task 9 appends the lifecycle methods to this same file)

```java
package com.example.blog.service;

import com.example.blog.dto.ArticleCreateRequest;
import com.example.blog.dto.ArticleResponse;
import com.example.blog.dto.ArticleSummaryResponse;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.model.Article;
import com.example.blog.model.Category;
import com.example.blog.model.Series;
import com.example.blog.model.Tag;
import com.example.blog.model.User;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.ArticleRepository;
import com.example.blog.repository.CategoryRepository;
import com.example.blog.repository.SeriesRepository;
import com.example.blog.repository.TagRepository;
import com.example.blog.repository.UserRepository;
import com.example.blog.util.SlugGenerator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

@Service
public class ArticleService {

    private final ArticleRepository articleRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final TagRepository tagRepository;
    private final SeriesRepository seriesRepository;
    private final ArticleMapper articleMapper;

    public ArticleService(
            ArticleRepository articleRepository,
            UserRepository userRepository,
            CategoryRepository categoryRepository,
            TagRepository tagRepository,
            SeriesRepository seriesRepository,
            ArticleMapper articleMapper) {
        this.articleRepository = articleRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.tagRepository = tagRepository;
        this.seriesRepository = seriesRepository;
        this.articleMapper = articleMapper;
    }

    public Page<ArticleSummaryResponse> listPublished(Pageable pageable) {
        return articleRepository.findByStatus(ArticleStatus.PUBLISHED, pageable)
                .map(articleMapper::toSummary);
    }

    @PreAuthorize("hasRole('AUTHOR')")
    public Page<ArticleSummaryResponse> listMine(String username, Pageable pageable) {
        User author = findUserOrThrow(username);
        return articleRepository.findByAuthorId(author.getId(), pageable)
                .map(articleMapper::toSummary);
    }

    public ArticleResponse getById(Long id, Authentication authentication) {
        Article article = findArticleOrThrow(id);
        if (article.getStatus() == ArticleStatus.PUBLISHED) {
            return articleMapper.toResponse(article);
        }
        if (isRealUser(authentication) && canSeeUnpublished(article, currentUser(authentication))) {
            return articleMapper.toResponse(article);
        }
        throw new ResourceNotFoundException("Article not found: " + id);
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR')")
    public ArticleResponse create(String username, ArticleCreateRequest request) {
        User author = findUserOrThrow(username);

        Article article = new Article();
        article.setTitle(request.title());
        article.setContent(request.content());
        article.setExcerpt(request.excerpt());
        article.setCoverImageUrl(request.coverImageUrl());
        article.setAuthor(author);
        article.setStatus(ArticleStatus.DRAFT);
        article.setSlug(SlugGenerator.generateUnique(request.title(), articleRepository::existsBySlug));
        applyCategory(article, request.categoryId());
        applyTags(article, request.tagIds());
        applySeries(article, request.seriesId(), author);

        articleRepository.save(article);
        return articleMapper.toResponse(article);
    }

    void applyCategory(Article article, Long categoryId) {
        if (categoryId == null) {
            article.setCategory(null);
            return;
        }
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + categoryId));
        article.setCategory(category);
    }

    void applyTags(Article article, Set<Long> tagIds) {
        if (tagIds == null || tagIds.isEmpty()) {
            article.setTags(new HashSet<>());
            return;
        }
        Set<Tag> tags = new HashSet<>();
        for (Long tagId : tagIds) {
            tags.add(tagRepository.findById(tagId)
                    .orElseThrow(() -> new ResourceNotFoundException("Tag not found: " + tagId)));
        }
        article.setTags(tags);
    }

    void applySeries(Article article, Long seriesId, User requester) {
        if (seriesId == null) {
            article.setSeries(null);
            return;
        }
        Series series = seriesRepository.findById(seriesId)
                .orElseThrow(() -> new ResourceNotFoundException("Series not found: " + seriesId));
        if (!series.getAuthor().getId().equals(requester.getId())) {
            throw new AccessDeniedException("Cannot attach an article to another author's series");
        }
        article.setSeries(series);
    }

    boolean canSeeUnpublished(Article article, User requester) {
        return requester.getRole() == Role.ADMIN || article.getAuthor().getId().equals(requester.getId());
    }

    void requireOwner(Article article, User requester) {
        if (!article.getAuthor().getId().equals(requester.getId())) {
            throw new AccessDeniedException("You do not own this article");
        }
    }

    void requireOwnerOrAdmin(Article article, User requester) {
        if (requester.getRole() != Role.ADMIN && !article.getAuthor().getId().equals(requester.getId())) {
            throw new AccessDeniedException("You do not own this article");
        }
    }

    boolean isRealUser(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    User currentUser(Authentication authentication) {
        return findUserOrThrow(authentication.getName());
    }

    User findUserOrThrow(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    Article findArticleOrThrow(Long id) {
        return articleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Article not found: " + id));
    }
}
```

(Helper methods are package-private, not `private`, because Task 9 appends the lifecycle-transition methods to this same class and reuses them — keeping everything in one file, so this is purely an access-modifier choice, not a cross-file concern.)

- [ ] **Step 4: Run test to verify it passes**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=ArticleServiceTest`
Expected: PASS, 9 tests green.

- [ ] **Step 5: `ArticleController` will not compile right now** (it still calls the old `getAllArticles()`/`getArticleById()`/`createArticle()`/`deleteArticle()` methods, which no longer exist). Task 10 replaces the controller. For this task's commit, temporarily stub the controller so the module compiles:

Replace the full contents of `backend/src/main/java/com/example/blog/controller/ArticleController.java` with:

```java
package com.example.blog.controller;

import com.example.blog.dto.ArticleCreateRequest;
import com.example.blog.dto.ArticleResponse;
import com.example.blog.service.ArticleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/articles")
public class ArticleController {

    private final ArticleService articleService;

    public ArticleController(ArticleService articleService) {
        this.articleService = articleService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ArticleResponse create(Authentication authentication, @Valid @RequestBody ArticleCreateRequest request) {
        return articleService.create(authentication.getName(), request);
    }

    @GetMapping("/{id}")
    public ArticleResponse getById(@PathVariable Long id, Authentication authentication) {
        return articleService.getById(id, authentication);
    }
}
```

(This is a real, working partial controller — not a placeholder — it just doesn't have every route yet. Task 10 adds the rest.)

- [ ] **Step 6: Run full suite**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test`
Expected: PASS. Note the old `ArticleController`-adjacent tests don't exist yet (none were ever written for the pre-Phase-1 scaffolding), so nothing else references the removed methods.

- [ ] **Step 7: Commit**

```bash
git add backend/src/main/java/com/example/blog/service/ArticleService.java \
        backend/src/main/java/com/example/blog/controller/ArticleController.java \
        backend/src/test/java/com/example/blog/service/ArticleServiceTest.java
git commit -m "Rewrite ArticleService: paginated read endpoints, RBAC-aware create"
```

---

## Task 9: `ArticleService` — lifecycle transitions (publish, make-private, trash, restore, update)

**Files:**
- Modify: `backend/src/main/java/com/example/blog/service/ArticleService.java` (append methods)
- Modify: `backend/src/test/java/com/example/blog/service/ArticleServiceTest.java` (append tests)

**Interfaces:**
- Consumes: everything from Task 8 (same class, same file).
- Produces: `.update(Long, String, ArticleUpdateRequest)`, `.publish(Long, String)`, `.makePrivate(Long, String)`, `.trash(Long, String)`, `.restore(Long, String)` — all on `ArticleService`. Used by `ArticleController` in Task 10.

- [ ] **Step 1: Append the failing tests to `ArticleServiceTest.java`**

```java
    @Test
    void updateAppliesOnlyProvidedFields() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.DRAFT);
        article.setTitle("Old title");
        article.setContent("Old content");
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(articleMapper.toResponse(article)).thenReturn(null);

        service.update(1L, "alice", new com.example.blog.dto.ArticleUpdateRequest(
                "New title", null, null, null, null, null, null, null));

        assertThat(article.getTitle()).isEqualTo("New title");
        assertThat(article.getContent()).isEqualTo("Old content");
    }

    @Test
    void updateRejectsNonOwner() {
        User owner = new User();
        owner.setId(1L);
        User stranger = new User();
        stranger.setId(2L);
        stranger.setUsername("mallory");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.DRAFT);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));

        assertThatThrownBy(() -> service.update(1L, "mallory", new com.example.blog.dto.ArticleUpdateRequest(
                "x", null, null, null, null, null, null, null)))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    void updateRejectsTrashedArticle() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.TRASH);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.update(1L, "alice", new com.example.blog.dto.ArticleUpdateRequest(
                "x", null, null, null, null, null, null, null)))
                .isInstanceOf(com.example.blog.exception.InvalidArticleStatusTransitionException.class);
    }

    @Test
    void publishSetsPublishedAtOnFirstPublish() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.DRAFT);
        article.setContent("real content");
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(articleMapper.toResponse(article)).thenReturn(null);

        service.publish(1L, "alice");

        assertThat(article.getStatus()).isEqualTo(ArticleStatus.PUBLISHED);
        assertThat(article.getPublishedAt()).isNotNull();
    }

    @Test
    void publishRejectsBlankContent() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.DRAFT);
        article.setContent("   ");
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.publish(1L, "alice"))
                .isInstanceOf(com.example.blog.exception.InvalidArticleStatusTransitionException.class);
    }

    @Test
    void publishRejectsFromTrash() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.TRASH);
        article.setContent("real content");
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.publish(1L, "alice"))
                .isInstanceOf(com.example.blog.exception.InvalidArticleStatusTransitionException.class);
    }

    @Test
    void publishDoesNotResetPublishedAtOnRepublish() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        var originalPublishedAt = java.time.LocalDateTime.now().minusDays(5);
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.PRIVATE);
        article.setContent("real content");
        article.setPublishedAt(originalPublishedAt);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(articleMapper.toResponse(article)).thenReturn(null);

        service.publish(1L, "alice");

        assertThat(article.getPublishedAt()).isEqualTo(originalPublishedAt);
    }

    @Test
    void makePrivateFromPublished() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.PUBLISHED);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(articleMapper.toResponse(article)).thenReturn(null);

        service.makePrivate(1L, "alice");

        assertThat(article.getStatus()).isEqualTo(ArticleStatus.PRIVATE);
    }

    @Test
    void makePrivateRejectsFromTrash() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.TRASH);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.makePrivate(1L, "alice"))
                .isInstanceOf(com.example.blog.exception.InvalidArticleStatusTransitionException.class);
    }

    @Test
    void trashStoresPreviousStatusAndStampsTrashedAt() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.PUBLISHED);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(articleMapper.toResponse(article)).thenReturn(null);

        service.trash(1L, "alice");

        assertThat(article.getStatus()).isEqualTo(ArticleStatus.TRASH);
        assertThat(article.getPreviousStatus()).isEqualTo(ArticleStatus.PUBLISHED);
        assertThat(article.getTrashedAt()).isNotNull();
    }

    @Test
    void trashAllowsAdminOnAnotherAuthorsArticle() {
        User owner = new User();
        owner.setId(1L);
        User admin = new User();
        admin.setId(2L);
        admin.setUsername("root");
        admin.setRole(Role.ADMIN);
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.PUBLISHED);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("root")).thenReturn(Optional.of(admin));
        when(articleMapper.toResponse(article)).thenReturn(null);

        service.trash(1L, "root");

        assertThat(article.getStatus()).isEqualTo(ArticleStatus.TRASH);
    }

    @Test
    void trashRejectsNonOwnerNonAdmin() {
        User owner = new User();
        owner.setId(1L);
        User stranger = new User();
        stranger.setId(2L);
        stranger.setUsername("mallory");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.PUBLISHED);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));

        assertThatThrownBy(() -> service.trash(1L, "mallory"))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    void restoreReturnsToPreviousStatusAndClearsTrashFields() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.TRASH);
        article.setPreviousStatus(ArticleStatus.PUBLISHED);
        article.setTrashedAt(java.time.LocalDateTime.now());
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(articleMapper.toResponse(article)).thenReturn(null);

        service.restore(1L, "alice");

        assertThat(article.getStatus()).isEqualTo(ArticleStatus.PUBLISHED);
        assertThat(article.getPreviousStatus()).isNull();
        assertThat(article.getTrashedAt()).isNull();
    }

    @Test
    void restoreRejectsNonTrashedArticle() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Article article = new Article();
        article.setId(1L);
        article.setAuthor(owner);
        article.setStatus(ArticleStatus.PUBLISHED);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.restore(1L, "alice"))
                .isInstanceOf(com.example.blog.exception.InvalidArticleStatusTransitionException.class);
    }
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=ArticleServiceTest`
Expected: FAIL — `update`/`publish`/`makePrivate`/`trash`/`restore` don't exist yet.

- [ ] **Step 3: Append the lifecycle methods to `ArticleService.java`**, just before the closing brace of the class (after `create`, before the package-private helper methods added in Task 8):

```java
    @Transactional
    @PreAuthorize("hasRole('AUTHOR')")
    public ArticleResponse update(Long id, String username, com.example.blog.dto.ArticleUpdateRequest request) {
        Article article = findArticleOrThrow(id);
        User requester = findUserOrThrow(username);
        requireOwner(article, requester);
        if (article.getStatus() == ArticleStatus.TRASH) {
            throw new com.example.blog.exception.InvalidArticleStatusTransitionException(
                    "Cannot edit a trashed article; restore it first");
        }

        if (request.title() != null) {
            article.setTitle(request.title());
        }
        if (request.content() != null) {
            article.setContent(request.content());
        }
        if (request.excerpt() != null) {
            article.setExcerpt(request.excerpt());
        }
        if (request.coverImageUrl() != null) {
            article.setCoverImageUrl(request.coverImageUrl());
        }
        if (request.commentsEnabled() != null) {
            article.setCommentsEnabled(request.commentsEnabled());
        }
        if (request.categoryId() != null) {
            applyCategory(article, request.categoryId());
        }
        if (request.tagIds() != null) {
            applyTags(article, request.tagIds());
        }
        if (request.seriesId() != null) {
            applySeries(article, request.seriesId(), requester);
        }
        article.setUpdatedAt(java.time.LocalDateTime.now());

        articleRepository.save(article);
        return articleMapper.toResponse(article);
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR')")
    public ArticleResponse publish(Long id, String username) {
        Article article = findArticleOrThrow(id);
        requireOwner(article, findUserOrThrow(username));
        if (article.getStatus() != ArticleStatus.DRAFT && article.getStatus() != ArticleStatus.PRIVATE) {
            throw new com.example.blog.exception.InvalidArticleStatusTransitionException(
                    article.getStatus(), ArticleStatus.PUBLISHED);
        }
        if (article.getContent() == null || article.getContent().isBlank()) {
            throw new com.example.blog.exception.InvalidArticleStatusTransitionException(
                    "Cannot publish an article with no content");
        }

        if (article.getPublishedAt() == null) {
            article.setPublishedAt(java.time.LocalDateTime.now());
        }
        article.setStatus(ArticleStatus.PUBLISHED);
        article.setUpdatedAt(java.time.LocalDateTime.now());
        articleRepository.save(article);
        return articleMapper.toResponse(article);
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR')")
    public ArticleResponse makePrivate(Long id, String username) {
        Article article = findArticleOrThrow(id);
        requireOwner(article, findUserOrThrow(username));
        if (article.getStatus() != ArticleStatus.DRAFT && article.getStatus() != ArticleStatus.PUBLISHED) {
            throw new com.example.blog.exception.InvalidArticleStatusTransitionException(
                    article.getStatus(), ArticleStatus.PRIVATE);
        }

        article.setStatus(ArticleStatus.PRIVATE);
        article.setUpdatedAt(java.time.LocalDateTime.now());
        articleRepository.save(article);
        return articleMapper.toResponse(article);
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR') or hasRole('ADMIN')")
    public ArticleResponse trash(Long id, String username) {
        Article article = findArticleOrThrow(id);
        User requester = findUserOrThrow(username);
        requireOwnerOrAdmin(article, requester);
        if (article.getStatus() == ArticleStatus.TRASH) {
            throw new com.example.blog.exception.InvalidArticleStatusTransitionException(
                    article.getStatus(), ArticleStatus.TRASH);
        }

        article.setPreviousStatus(article.getStatus());
        article.setStatus(ArticleStatus.TRASH);
        article.setTrashedAt(java.time.LocalDateTime.now());
        article.setUpdatedAt(java.time.LocalDateTime.now());
        articleRepository.save(article);
        return articleMapper.toResponse(article);
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR') or hasRole('ADMIN')")
    public ArticleResponse restore(Long id, String username) {
        Article article = findArticleOrThrow(id);
        User requester = findUserOrThrow(username);
        requireOwnerOrAdmin(article, requester);
        if (article.getStatus() != ArticleStatus.TRASH || article.getPreviousStatus() == null) {
            throw new com.example.blog.exception.InvalidArticleStatusTransitionException(
                    "Article is not in the trash");
        }

        article.setStatus(article.getPreviousStatus());
        article.setPreviousStatus(null);
        article.setTrashedAt(null);
        article.setUpdatedAt(java.time.LocalDateTime.now());
        articleRepository.save(article);
        return articleMapper.toResponse(article);
    }
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=ArticleServiceTest`
Expected: PASS, 22 tests green (9 from Task 8 + 13 new).

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/example/blog/service/ArticleService.java \
        backend/src/test/java/com/example/blog/service/ArticleServiceTest.java
git commit -m "Add Article lifecycle transitions: update, publish, make-private, trash, restore"
```

---

## Task 10: `ArticleController` — full route set + tests, push

**Files:**
- Modify: `backend/src/main/java/com/example/blog/controller/ArticleController.java` (full rewrite)
- Test: `backend/src/test/java/com/example/blog/controller/ArticleControllerTest.java`

**Interfaces:**
- Consumes: `ArticleService` (Tasks 8-9).
- Produces: full route set per spec §4.

- [ ] **Step 1: Rewrite `ArticleController`**

```java
package com.example.blog.controller;

import com.example.blog.dto.ArticleCreateRequest;
import com.example.blog.dto.ArticleResponse;
import com.example.blog.dto.ArticleSummaryResponse;
import com.example.blog.dto.ArticleUpdateRequest;
import com.example.blog.service.ArticleService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/articles")
public class ArticleController {

    private final ArticleService articleService;

    public ArticleController(ArticleService articleService) {
        this.articleService = articleService;
    }

    @GetMapping
    public Page<ArticleSummaryResponse> listPublished(Pageable pageable) {
        return articleService.listPublished(pageable);
    }

    @GetMapping("/mine")
    public Page<ArticleSummaryResponse> listMine(Authentication authentication, Pageable pageable) {
        return articleService.listMine(authentication.getName(), pageable);
    }

    @GetMapping("/{id}")
    public ArticleResponse getById(@PathVariable Long id, Authentication authentication) {
        return articleService.getById(id, authentication);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ArticleResponse create(Authentication authentication, @Valid @RequestBody ArticleCreateRequest request) {
        return articleService.create(authentication.getName(), request);
    }

    @PatchMapping("/{id}")
    public ArticleResponse update(
            @PathVariable Long id,
            Authentication authentication,
            @Valid @RequestBody ArticleUpdateRequest request) {
        return articleService.update(id, authentication.getName(), request);
    }

    @PostMapping("/{id}/publish")
    public ArticleResponse publish(@PathVariable Long id, Authentication authentication) {
        return articleService.publish(id, authentication.getName());
    }

    @PostMapping("/{id}/make-private")
    public ArticleResponse makePrivate(@PathVariable Long id, Authentication authentication) {
        return articleService.makePrivate(id, authentication.getName());
    }

    @PostMapping("/{id}/trash")
    public ArticleResponse trash(@PathVariable Long id, Authentication authentication) {
        return articleService.trash(id, authentication.getName());
    }

    @PostMapping("/{id}/restore")
    public ArticleResponse restore(@PathVariable Long id, Authentication authentication) {
        return articleService.restore(id, authentication.getName());
    }
}
```

- [ ] **Step 2: Write `ArticleControllerTest`**

```java
package com.example.blog.controller;

import com.example.blog.dto.ArticleCreateRequest;
import com.example.blog.dto.ArticleResponse;
import com.example.blog.dto.ArticleSummaryResponse;
import com.example.blog.dto.ArticleUpdateRequest;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.security.JwtAuthenticationFilter;
import com.example.blog.service.ArticleService;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = ArticleController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class ArticleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ArticleService articleService;

    private ArticleSummaryResponse summary() {
        return new ArticleSummaryResponse(
                1L, "Title", "title", "excerpt", null, ArticleStatus.PUBLISHED,
                2L, "alice", null, null, Set.of(), null, LocalDateTime.now(), LocalDateTime.now());
    }

    private ArticleResponse response(ArticleStatus status) {
        return new ArticleResponse(
                1L, "Title", "title", "excerpt", "content", null, status, true,
                2L, "alice", null, null, Set.of(), null, LocalDateTime.now(), LocalDateTime.now(), LocalDateTime.now());
    }

    @Test
    void listPublishedReturnsPageWithoutAuth() throws Exception {
        when(articleService.listPublished(any())).thenReturn(new PageImpl<>(List.of(summary())));

        mockMvc.perform(get("/api/articles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Title"));
    }

    @Test
    void listMineReturnsCallerPage() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(articleService.listMine(eq("alice"), any())).thenReturn(new PageImpl<>(List.of(summary())));

        mockMvc.perform(get("/api/articles/mine").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].authorUsername").value("alice"));
    }

    @Test
    void getByIdReturnsArticle() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(articleService.getById(eq(1L), any())).thenReturn(response(ArticleStatus.PUBLISHED));

        mockMvc.perform(get("/api/articles/1").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    void createReturns201() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(articleService.create(eq("alice"), any())).thenReturn(response(ArticleStatus.DRAFT));

        mockMvc.perform(post("/api/articles")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                new ArticleCreateRequest("Title", "content", null, null, null, null, null))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void createRejectsBlankTitle() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(post("/api/articles")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                new ArticleCreateRequest("", null, null, null, null, null, null))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateReturnsUpdatedArticle() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(articleService.update(eq(1L), eq("alice"), any())).thenReturn(response(ArticleStatus.DRAFT));

        mockMvc.perform(patch("/api/articles/1")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                new ArticleUpdateRequest("New title", null, null, null, null, null, null, null))))
                .andExpect(status().isOk());
    }

    @Test
    void publishReturnsPublishedArticle() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(articleService.publish(1L, "alice")).thenReturn(response(ArticleStatus.PUBLISHED));

        mockMvc.perform(post("/api/articles/1/publish").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    void makePrivateReturnsPrivateArticle() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(articleService.makePrivate(1L, "alice")).thenReturn(response(ArticleStatus.PRIVATE));

        mockMvc.perform(post("/api/articles/1/make-private").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PRIVATE"));
    }

    @Test
    void trashReturnsTrashedArticle() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(articleService.trash(1L, "alice")).thenReturn(response(ArticleStatus.TRASH));

        mockMvc.perform(post("/api/articles/1/trash").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TRASH"));
    }

    @Test
    void restoreReturnsRestoredArticle() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(articleService.restore(1L, "alice")).thenReturn(response(ArticleStatus.PUBLISHED));

        mockMvc.perform(post("/api/articles/1/restore").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }
}
```

- [ ] **Step 3: Run tests**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=ArticleControllerTest`
Expected: PASS, 10 tests green.

- [ ] **Step 4: Run full suite**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test`
Expected: PASS, all tests green.

- [ ] **Step 5: Commit and push**

```bash
git add backend/src/main/java/com/example/blog/controller/ArticleController.java \
        backend/src/test/java/com/example/blog/controller/ArticleControllerTest.java
git commit -m "Add full ArticleController route set: list, get, create, update, lifecycle transitions"
git push origin yasmine
```

---

## Task 11: Scheduled trash-cleanup job

**Files:**
- Modify: `backend/src/main/java/com/example/blog/BlogApplication.java`
- Create: `backend/src/main/java/com/example/blog/service/ArticleTrashCleanupJob.java`
- Test: `backend/src/test/java/com/example/blog/service/ArticleTrashCleanupJobTest.java`

**Interfaces:**
- Consumes: `ArticleRepository.findByStatusAndTrashedAtBefore` (Task 7).
- Produces: `ArticleTrashCleanupJob.purgeExpiredTrash()`, called daily by Spring's scheduler once `@EnableScheduling` is active.

- [ ] **Step 1: Write the failing test**

```java
package com.example.blog.service;

import com.example.blog.model.Article;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.repository.ArticleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArticleTrashCleanupJobTest {

    @Mock private ArticleRepository articleRepository;

    private ArticleTrashCleanupJob job;

    @BeforeEach
    void setUp() {
        job = new ArticleTrashCleanupJob(articleRepository);
    }

    @Test
    void deletesArticlesTrashedOverThirtyDaysAgo() {
        Article expired = new Article();
        expired.setId(1L);
        when(articleRepository.findByStatusAndTrashedAtBefore(eq(ArticleStatus.TRASH), any()))
                .thenReturn(List.of(expired));

        job.purgeExpiredTrash();

        verify(articleRepository).deleteAll(List.of(expired));
    }

    @Test
    void queriesWithThirtyDayCutoff() {
        when(articleRepository.findByStatusAndTrashedAtBefore(eq(ArticleStatus.TRASH), any()))
                .thenReturn(List.of());
        ArgumentCaptor<LocalDateTime> cutoffCaptor = ArgumentCaptor.forClass(LocalDateTime.class);

        LocalDateTime before = LocalDateTime.now().minusDays(30);
        job.purgeExpiredTrash();
        LocalDateTime after = LocalDateTime.now().minusDays(30);

        verify(articleRepository).findByStatusAndTrashedAtBefore(eq(ArticleStatus.TRASH), cutoffCaptor.capture());
        assertThat(cutoffCaptor.getValue()).isBetween(before.minusSeconds(2), after.plusSeconds(2));
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=ArticleTrashCleanupJobTest`
Expected: FAIL — `ArticleTrashCleanupJob` does not exist.

- [ ] **Step 3: Write `ArticleTrashCleanupJob`**

```java
package com.example.blog.service;

import com.example.blog.model.Article;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.repository.ArticleRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class ArticleTrashCleanupJob {

    private static final int RETENTION_DAYS = 30;

    private final ArticleRepository articleRepository;

    public ArticleTrashCleanupJob(ArticleRepository articleRepository) {
        this.articleRepository = articleRepository;
    }

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void purgeExpiredTrash() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(RETENTION_DAYS);
        List<Article> expired = articleRepository.findByStatusAndTrashedAtBefore(ArticleStatus.TRASH, cutoff);
        articleRepository.deleteAll(expired);
    }
}
```

- [ ] **Step 4: Enable scheduling in `BlogApplication`**

Replace the full contents of `backend/src/main/java/com/example/blog/BlogApplication.java` with:

```java
package com.example.blog;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BlogApplication {

	public static void main(String[] args) {
		SpringApplication.run(BlogApplication.class, args);
	}

}
```

- [ ] **Step 5: Run test to verify it passes**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test -Dtest=ArticleTrashCleanupJobTest`
Expected: PASS, 2 tests green.

- [ ] **Step 6: Run full suite (confirms `@EnableScheduling` doesn't break context load)**

Run: `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd test`
Expected: PASS, all tests green.

- [ ] **Step 7: Commit and push**

```bash
git add backend/src/main/java/com/example/blog/BlogApplication.java \
        backend/src/main/java/com/example/blog/service/ArticleTrashCleanupJob.java \
        backend/src/test/java/com/example/blog/service/ArticleTrashCleanupJobTest.java
git commit -m "Add scheduled 30-day trash cleanup job for Article"
git push origin yasmine
```

---

## Task 12: End-to-end manual smoke verification

**Files:** none (verification only).

- [ ] **Step 1: Confirm the dev containers are up**

Run: `docker ps --filter name=blog-oracle-db --filter name=blog-redis-cache`
Expected: both `Up`. If not, `docker compose up -d` from the repo root.

- [ ] **Step 2: Boot the app**

Run (background): `cd backend && MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./mvnw.cmd spring-boot:run`
Expected log line: `Started BlogApplication in ...` and a Flyway line showing `Current version of schema "BLOG_ADMIN": 4`.

- [ ] **Step 3: Exercise the golden path with curl** — register an author, promote via direct DB update (no admin exists yet in a fresh DB, so bootstrap one manually for this smoke test only), create/publish/trash/restore an article, hit the public feed anonymously.

```bash
# Register a user (becomes READER)
curl -s -X POST http://localhost:8080/api/auth/register -H "Content-Type: application/json" \
  -d '{"username":"phase2author","email":"phase2author@example.com","password":"Password123!"}'

# Promote to AUTHOR directly in the dev DB (no admin workflow exercised here — that's Phase 1, already smoke-tested)
docker exec blog-oracle-db bash -c "sqlplus -s blog_admin/BlogSecret2026!@//localhost:1521/BLOG_DB <<'EOF'
UPDATE users SET role = 'AUTHOR' WHERE username = 'phase2author';
COMMIT;
EOF"

# Login, capture access token
ACCESS_TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"username":"phase2author","password":"Password123!"}' | grep -o '"accessToken":"[^"]*"' | cut -d'"' -f4)

# Create a draft article
ARTICLE_ID=$(curl -s -X POST http://localhost:8080/api/articles \
  -H "Authorization: Bearer $ACCESS_TOKEN" -H "Content-Type: application/json" \
  -d '{"title":"My First Narrative Piece","content":"Once upon a time..."}' | grep -o '"id":[0-9]*' | head -1 | grep -o '[0-9]*')

echo "Article id: $ARTICLE_ID"

# Anonymous GET on the draft should 404 (hidden)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" http://localhost:8080/api/articles/$ARTICLE_ID

# Publish it
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST http://localhost:8080/api/articles/$ARTICLE_ID/publish \
  -H "Authorization: Bearer $ACCESS_TOKEN"

# Anonymous public feed should now include it
curl -s http://localhost:8080/api/articles | grep "My First Narrative Piece" && echo "FOUND IN PUBLIC FEED"

# Trash it, confirm it drops out of the public feed
curl -s -X POST http://localhost:8080/api/articles/$ARTICLE_ID/trash -H "Authorization: Bearer $ACCESS_TOKEN" > /dev/null
curl -s http://localhost:8080/api/articles | grep -q "My First Narrative Piece" && echo "STILL VISIBLE (BUG)" || echo "correctly hidden after trash"

# Restore it, confirm status is back to PUBLISHED
curl -s -X POST http://localhost:8080/api/articles/$ARTICLE_ID/restore -H "Authorization: Bearer $ACCESS_TOKEN" | grep -o '"status":"[^"]*"'

# Categories/tags endpoints reachable anonymously
curl -s -w "\nHTTP_STATUS:%{http_code}\n" http://localhost:8080/api/categories
curl -s -w "\nHTTP_STATUS:%{http_code}\n" http://localhost:8080/api/tags
```

Expected: draft is 404 to anonymous; publish returns `"status":"PUBLISHED"`; article appears in the public feed after publish; article disappears from the public feed after trash; restore returns `"status":"PUBLISHED"` again; categories/tags return `200` with a JSON array (possibly empty, since none are seeded yet).

- [ ] **Step 4: Stop the app**

Run: find the java.exe PID for the `spring-boot:run` process (as in the Phase 1 smoke test) and `taskkill //F //PID <pid>`.

- [ ] **Step 5: If everything above matched expectations, no code changes are needed — this task is verification-only, nothing to commit.** If something didn't match, fix the specific defect, add a regression test for it in the relevant Task's test file above, re-run that task's full test file, then commit with a message describing the specific bug fixed and push.
