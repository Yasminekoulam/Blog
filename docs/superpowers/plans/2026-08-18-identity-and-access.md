# Identity & Access (Phase 1) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build authentication (JWT access + rotating refresh tokens), RBAC (`READER`/`AUTHOR`/`ADMIN`), and the Reader→Author request workflow for the blog backend.

**Architecture:** Layered `controller → service → repository`, DTOs as records at the boundary, Flyway-versioned schema, Spring Security with a stateless JWT filter, `@PreAuthorize` method security, RFC 7807 `ProblemDetail` error responses.

**Tech Stack:** Spring Boot 4.1 (Java 17), Spring Security, Spring Data JPA + Oracle, Flyway, Redis (token blacklist), `jjwt` 0.12.6, Lombok.

**Spec:** `ARCHITECTURE_BACKEND.md` (§5.1 schema, §6 RBAC matrix, §7 auth flow, §8 API design)

## Global Constraints

- Java baseline is **17**, not 21 (`backend/pom.xml` — installed JDK on this machine is 17; Spring Boot 4.1's minimum is 17 anyway).
- All entity/DTO/service/controller code lives under `com.example.blog` (already renamed from `com.exemple.blog`).
- Package casing follows the existing convention: enum packages are lowercase (`model.enums`, matching the earlier `model.Enum` → `model.enums` fix).
- Every new package (`security`, `dto`, `mapper`, `exception`) follows the existing flat, package-by-layer style (`controller`, `service`, `repository`, `model`) — do not introduce package-by-feature.
- Entities keep the existing Lombok style: `@Getter @Setter` only, no builders, mutation via setters.
- **Prerequisite for every "run" step below:** the Oracle container must be up and healthy — `docker compose up -d database` from the repo root, then wait for it to report healthy (`docker compose ps`; first boot of `gvenzl/oracle-free` can take 1-3 minutes). Redis (`docker compose up -d cache`) is only required starting at Task 4 (blacklist) and Task 10 (full smoke test); its connection is lazy so earlier `contextLoads` runs work without it.
- **Prerequisite for any Maven command:** the JDK's `cacerts` truststore must trust this machine's Avast TLS-interception root (see the chat history for the one-time `keytool -importcert` fix). Without it, every `mvnw` command that needs to resolve a new dependency fails with a `PKIX path building failed` error.
- Test doubles: Mockito for service-layer unit tests, `@WebMvcTest` + `@AutoConfigureMockMvc(addFilters = false)` for controller slice tests (the security filter chain itself is verified functionally in Task 10's manual smoke test, not re-tested per slice — `@PreAuthorize` is inert with filters disabled, so RBAC enforcement is a Task 10 concern). No repository-level (`@DataJpaTest`) tests in this phase — there's no embedded test database configured (the project is Oracle-only), so repository correctness rides on the Task 1/2 `contextLoads` runs (schema applies, context boots) and the Task 10 smoke test (real queries against the real Oracle container). Adding Testcontainers is worth considering later, but is out of scope here (YAGNI for a single phase).
- Test framework: JUnit 5 + AssertJ + Mockito, all transitively provided by the existing `spring-boot-starter-*-test` dependencies — no new test dependency needed.
- Use `@MockitoBean` (`org.springframework.test.context.bean.override.mockito.MockitoBean`) in controller tests, **not** the deprecated `@MockBean`.

---

### Task 1: Dependencies, Flyway baseline, and the Oracle `TEXT`-column fix

**Files:**
- Modify: `backend/pom.xml`
- Modify: `backend/src/main/resources/application.yaml`
- Modify: `backend/src/main/java/com/example/blog/model/Article.java`
- Modify: `backend/src/main/java/com/example/blog/model/Comment.java`
- Create: `backend/src/main/resources/db/migration/V1__baseline.sql`
- Test: `backend/src/test/java/com/example/blog/BlogApplicationTests.java` (existing, unmodified)

**Interfaces:**
- Produces: a Flyway-managed schema (`users`, `categories`, `tags`, `articles`, `article_tags`, `comments`) that later tasks' migrations build on.

- [ ] **Step 1: Add dependencies to `backend/pom.xml`**

Add inside `<dependencies>`, after the existing `spring-boot-starter-websocket`/`spring-boot-starter-data-redis` entries:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-core</artifactId>
</dependency>
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-database-oracle</artifactId>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-api</artifactId>
    <version>0.12.6</version>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-impl</artifactId>
    <version>0.12.6</version>
    <scope>runtime</scope>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-jackson</artifactId>
    <version>0.12.6</version>
    <scope>runtime</scope>
</dependency>
```

- [ ] **Step 2: Fix the invalid Oracle column type in `Article.java` and `Comment.java`**

In `backend/src/main/java/com/example/blog/model/Article.java`, replace:

```java
    @Column(columnDefinition = "TEXT")
    private String content;
```

with:

```java
    @Lob
    private String content;
```

In `backend/src/main/java/com/example/blog/model/Comment.java`, replace:

```java
    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;
```

with:

```java
    @Lob
    @Column(nullable = false)
    private String content;
```

(`columnDefinition = "TEXT"` is a Postgres/MySQL type; Oracle has no `TEXT` type. Both files already `import jakarta.persistence.*;`, so `@Lob` needs no new import.)

- [ ] **Step 3: Switch off `ddl-auto` and turn on Flyway in `application.yaml`**

Replace the `hibernate.ddl-auto` line and add a `flyway` block:

```yaml
spring:
  application:
    name: narrative-blog

  datasource:
    url: jdbc:oracle:thin:@localhost:1521/BLOG_DB
    username: ${DB_USERNAME:blog_admin}
    password: ${DB_PASSWORD:BlogSecret2026!}
    driver-class-name: oracle.jdbc.OracleDriver

  jpa:
    hibernate:
      ddl-auto: validate
    show-sql: false
    properties:
      hibernate:
        format_sql: true
        dialect: org.hibernate.dialect.OracleDialect

  flyway:
    enabled: true
    locations: classpath:db/migration

  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}
```

(`ddl-auto: validate` makes Hibernate check the Flyway-created schema against the entity mappings at startup instead of silently drifting.)

- [ ] **Step 4: Write `backend/src/main/resources/db/migration/V1__baseline.sql`**

```sql
CREATE TABLE users (
    id NUMBER(19,0) GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    username VARCHAR2(255) NOT NULL,
    email VARCHAR2(255) NOT NULL,
    password VARCHAR2(255) NOT NULL,
    role VARCHAR2(20) NOT NULL,
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE categories (
    id NUMBER(19,0) GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    name VARCHAR2(255) NOT NULL,
    CONSTRAINT uk_categories_name UNIQUE (name)
);

CREATE TABLE tags (
    id NUMBER(19,0) GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    name VARCHAR2(255) NOT NULL,
    CONSTRAINT uk_tags_name UNIQUE (name)
);

CREATE TABLE articles (
    id NUMBER(19,0) GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    title VARCHAR2(255) NOT NULL,
    content CLOB,
    published NUMBER(1) DEFAULT 0 NOT NULL,
    created_at TIMESTAMP,
    author_id NUMBER(19,0) NOT NULL,
    category_id NUMBER(19,0),
    CONSTRAINT fk_articles_author FOREIGN KEY (author_id) REFERENCES users (id),
    CONSTRAINT fk_articles_category FOREIGN KEY (category_id) REFERENCES categories (id)
);

CREATE TABLE article_tags (
    article_id NUMBER(19,0) NOT NULL,
    tag_id NUMBER(19,0) NOT NULL,
    CONSTRAINT pk_article_tags PRIMARY KEY (article_id, tag_id),
    CONSTRAINT fk_article_tags_article FOREIGN KEY (article_id) REFERENCES articles (id),
    CONSTRAINT fk_article_tags_tag FOREIGN KEY (tag_id) REFERENCES tags (id)
);

CREATE TABLE comments (
    id NUMBER(19,0) GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    content CLOB NOT NULL,
    created_at TIMESTAMP,
    article_id NUMBER(19,0) NOT NULL,
    user_id NUMBER(19,0) NOT NULL,
    CONSTRAINT fk_comments_article FOREIGN KEY (article_id) REFERENCES articles (id),
    CONSTRAINT fk_comments_user FOREIGN KEY (user_id) REFERENCES users (id)
);
```

- [ ] **Step 5: Run the existing context test to verify the migration applies cleanly**

Ensure the Oracle container is up (`docker compose up -d database`, wait for healthy), then run:

`cd backend && ./mvnw test -Dtest=BlogApplicationTests`

Expected: `contextLoads` PASSES. This confirms Flyway created the schema successfully and Hibernate's `validate` check found no mismatch against the (unchanged) entities.

- [ ] **Step 6: Commit**

```bash
git add backend/pom.xml backend/src/main/resources/application.yaml backend/src/main/java/com/example/blog/model/Article.java backend/src/main/java/com/example/blog/model/Comment.java backend/src/main/resources/db/migration/V1__baseline.sql
git commit -m "Introduce Flyway and Phase 1 dependencies"
```

---

### Task 2: Phase 1 schema — `User` fields, `RefreshToken`, `AuthorRequest`

**Files:**
- Modify: `backend/src/main/java/com/example/blog/model/enums/Role.java`
- Modify: `backend/src/main/java/com/example/blog/model/User.java`
- Modify: `backend/src/main/java/com/example/blog/repository/UserRepository.java`
- Create: `backend/src/main/java/com/example/blog/model/enums/AuthorRequestStatus.java`
- Create: `backend/src/main/java/com/example/blog/model/RefreshToken.java`
- Create: `backend/src/main/java/com/example/blog/model/AuthorRequest.java`
- Create: `backend/src/main/java/com/example/blog/repository/RefreshTokenRepository.java`
- Create: `backend/src/main/java/com/example/blog/repository/AuthorRequestRepository.java`
- Create: `backend/src/main/resources/db/migration/V2__identity_and_access.sql`
- Test: `backend/src/test/java/com/example/blog/BlogApplicationTests.java` (existing, unmodified)

**Interfaces:**
- Produces: `User.isEnabled()/getCreatedAt()/getUpdatedAt()`, `RefreshToken` (`getTokenHash/setTokenHash`, `getUser/setUser`, `getExpiresAt/setExpiresAt`, `isRevoked/setRevoked`), `AuthorRequest` (`getStatus/setStatus`, `getMotivation/setMotivation`, `getUser/setUser`, `getReviewedBy/setReviewedBy`, `getReviewedAt/setReviewedAt`), `UserRepository.existsByUsername(String): boolean`, `UserRepository.existsByEmail(String): boolean`, `RefreshTokenRepository.findByTokenHash(String): Optional<RefreshToken>`, `AuthorRequestRepository.existsByUserIdAndStatus(Long, AuthorRequestStatus): boolean`, `AuthorRequestRepository.findByStatus(AuthorRequestStatus): List<AuthorRequest>` — all consumed by Task 6/8's services.

- [ ] **Step 1: Rename `Role.USER` to `Role.READER`**

`backend/src/main/java/com/example/blog/model/enums/Role.java`:

```java
package com.example.blog.model.enums;

public enum Role {
    ADMIN,
    AUTHOR,
    READER
}
```

- [ ] **Step 2: Add Phase 1 fields to `User` and default new registrations to `READER`**

`backend/src/main/java/com/example/blog/model/User.java`:

```java
package com.example.blog.model;

import com.example.blog.model.enums.Role;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter
@Setter
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role = Role.READER;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();
}
```

- [ ] **Step 3: Add `existsByUsername`/`existsByEmail` to `UserRepository`**

`backend/src/main/java/com/example/blog/repository/UserRepository.java`:

```java
package com.example.blog.repository;

import com.example.blog.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);
    boolean existsByEmail(String email);
}
```

- [ ] **Step 4: Create `AuthorRequestStatus`**

`backend/src/main/java/com/example/blog/model/enums/AuthorRequestStatus.java`:

```java
package com.example.blog.model.enums;

public enum AuthorRequestStatus {
    PENDING,
    APPROVED,
    REJECTED
}
```

- [ ] **Step 5: Create the `RefreshToken` entity**

`backend/src/main/java/com/example/blog/model/RefreshToken.java`:

```java
package com.example.blog.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "refresh_tokens")
@Getter
@Setter
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private boolean revoked = false;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
```

- [ ] **Step 6: Create the `AuthorRequest` entity**

`backend/src/main/java/com/example/blog/model/AuthorRequest.java`:

```java
package com.example.blog.model;

import com.example.blog.model.enums.AuthorRequestStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "author_requests")
@Getter
@Setter
public class AuthorRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AuthorRequestStatus status = AuthorRequestStatus.PENDING;

    @Column(nullable = false, length = 1000)
    private String motivation;

    @ManyToOne
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
```

- [ ] **Step 7: Create the two new repositories**

`backend/src/main/java/com/example/blog/repository/RefreshTokenRepository.java`:

```java
package com.example.blog.repository;

import com.example.blog.model.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByTokenHash(String tokenHash);
}
```

`backend/src/main/java/com/example/blog/repository/AuthorRequestRepository.java`:

```java
package com.example.blog.repository;

import com.example.blog.model.AuthorRequest;
import com.example.blog.model.enums.AuthorRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuthorRequestRepository extends JpaRepository<AuthorRequest, Long> {
    boolean existsByUserIdAndStatus(Long userId, AuthorRequestStatus status);
    List<AuthorRequest> findByStatus(AuthorRequestStatus status);
}
```

- [ ] **Step 8: Write the migration**

`backend/src/main/resources/db/migration/V2__identity_and_access.sql`:

```sql
ALTER TABLE users ADD enabled NUMBER(1) DEFAULT 1 NOT NULL;
ALTER TABLE users ADD created_at TIMESTAMP DEFAULT SYSTIMESTAMP NOT NULL;
ALTER TABLE users ADD updated_at TIMESTAMP DEFAULT SYSTIMESTAMP NOT NULL;

CREATE TABLE refresh_tokens (
    id NUMBER(19,0) GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    token_hash VARCHAR2(64) NOT NULL,
    user_id NUMBER(19,0) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    revoked NUMBER(1) DEFAULT 0 NOT NULL,
    created_at TIMESTAMP DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT uk_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE author_requests (
    id NUMBER(19,0) GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    user_id NUMBER(19,0) NOT NULL,
    status VARCHAR2(20) NOT NULL,
    motivation VARCHAR2(1000) NOT NULL,
    reviewed_by NUMBER(19,0),
    reviewed_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT fk_author_requests_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_author_requests_reviewer FOREIGN KEY (reviewed_by) REFERENCES users (id)
);
```

- [ ] **Step 9: Run the context test to verify the new migration and entities are consistent**

`cd backend && ./mvnw test -Dtest=BlogApplicationTests`

Expected: `contextLoads` PASSES.

- [ ] **Step 10: Commit**

```bash
git add backend/src/main/java/com/example/blog/model backend/src/main/java/com/example/blog/repository backend/src/main/resources/db/migration/V2__identity_and_access.sql
git commit -m "Add Phase 1 schema: user fields, refresh tokens, author requests"
```

---

### Task 3: Token services — `JwtService` and `TokenBlacklistService`

**Files:**
- Create: `backend/src/main/java/com/example/blog/security/JwtService.java`
- Create: `backend/src/main/java/com/example/blog/security/TokenBlacklistService.java`
- Test: `backend/src/test/java/com/example/blog/security/JwtServiceTest.java`
- Test: `backend/src/test/java/com/example/blog/security/TokenBlacklistServiceTest.java`
- Modify: `backend/src/main/resources/application.yaml`

**Interfaces:**
- Consumes: `com.example.blog.model.User` (`getUsername()`, `getRole()`).
- Produces: `JwtService.generateAccessToken(User): String`, `extractUsername(String): String`, `extractRole(String): String`, `extractExpiration(String): Date`, `isTokenValid(String): boolean`, `generateRawRefreshToken(): String`, `hashToken(String): String`, `getAccessTokenTtlSeconds(): long`; `TokenBlacklistService.blacklist(String, Duration): void`, `isBlacklisted(String): boolean` — both consumed by Task 4 (filter) and Task 6 (`AuthService`).

- [ ] **Step 1: Add JWT config to `application.yaml`**

Append at the root level (same indentation as `spring:`):

```yaml
app:
  jwt:
    secret: ${JWT_SECRET:a-dev-only-change-me-secret-key-that-is-long-enough-for-hs256!!}
    access-token-ttl-minutes: 15
    refresh-token-ttl-days: 30
```

- [ ] **Step 2: Write the failing test for `JwtService`**

`backend/src/test/java/com/example/blog/security/JwtServiceTest.java`:

```java
package com.example.blog.security;

import com.example.blog.model.User;
import com.example.blog.model.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final String SECRET = "test-secret-key-that-is-long-enough-for-hs256-signing!!";

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(SECRET, 15);
    }

    @Test
    void generatesTokenContainingUsernameAndRole() {
        User user = new User();
        user.setUsername("alice");
        user.setRole(Role.READER);

        String token = jwtService.generateAccessToken(user);

        assertThat(jwtService.extractUsername(token)).isEqualTo("alice");
        assertThat(jwtService.extractRole(token)).isEqualTo("READER");
        assertThat(jwtService.isTokenValid(token)).isTrue();
    }

    @Test
    void rejectsTokenSignedWithADifferentSecret() {
        User user = new User();
        user.setUsername("alice");
        user.setRole(Role.READER);
        JwtService otherService = new JwtService("a-completely-different-secret-key-value-here!!", 15);
        String token = otherService.generateAccessToken(user);

        assertThat(jwtService.isTokenValid(token)).isFalse();
    }

    @Test
    void rejectsExpiredToken() {
        JwtService expiredService = new JwtService(SECRET, -1);
        User user = new User();
        user.setUsername("alice");
        user.setRole(Role.READER);
        String token = expiredService.generateAccessToken(user);

        assertThat(expiredService.isTokenValid(token)).isFalse();
    }

    @Test
    void generatesUniqueRawRefreshTokens() {
        String first = jwtService.generateRawRefreshToken();
        String second = jwtService.generateRawRefreshToken();

        assertThat(first).isNotEqualTo(second);
        assertThat(first).isNotBlank();
    }

    @Test
    void hashesTokenDeterministically() {
        String raw = "some-refresh-token-value";

        assertThat(jwtService.hashToken(raw)).isEqualTo(jwtService.hashToken(raw));
        assertThat(jwtService.hashToken(raw)).hasSize(64);
    }

    @Test
    void exposesConfiguredAccessTokenTtlInSeconds() {
        assertThat(jwtService.getAccessTokenTtlSeconds()).isEqualTo(900L);
    }
}
```

- [ ] **Step 3: Run the test to verify it fails**

`cd backend && ./mvnw test -Dtest=JwtServiceTest`

Expected: FAIL with "cannot find symbol: class JwtService".

- [ ] **Step 4: Implement `JwtService`**

`backend/src/main/java/com/example/blog/security/JwtService.java`:

```java
package com.example.blog.security;

import com.example.blog.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long accessTokenTtlMinutes;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.access-token-ttl-minutes}") long accessTokenTtlMinutes) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTokenTtlMinutes = accessTokenTtlMinutes;
    }

    public String generateAccessToken(User user) {
        Date now = new Date();
        Date expiration = new Date(now.getTime() + Duration.ofMinutes(accessTokenTtlMinutes).toMillis());
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("role", user.getRole().name())
                .issuedAt(now)
                .expiration(expiration)
                .signWith(signingKey)
                .compact();
    }

    public String extractUsername(String accessToken) {
        return parseClaims(accessToken).getSubject();
    }

    public String extractRole(String accessToken) {
        return parseClaims(accessToken).get("role", String.class);
    }

    public Date extractExpiration(String accessToken) {
        return parseClaims(accessToken).getExpiration();
    }

    public boolean isTokenValid(String accessToken) {
        try {
            parseClaims(accessToken);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public String generateRawRefreshToken() {
        byte[] randomBytes = new byte[32];
        new SecureRandom().nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    public String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public long getAccessTokenTtlSeconds() {
        return Duration.ofMinutes(accessTokenTtlMinutes).toSeconds();
    }

    private Claims parseClaims(String accessToken) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(accessToken)
                .getPayload();
    }
}
```

- [ ] **Step 5: Run the test to verify it passes**

`cd backend && ./mvnw test -Dtest=JwtServiceTest`

Expected: PASS (6 tests).

- [ ] **Step 6: Write the failing test for `TokenBlacklistService`**

`backend/src/test/java/com/example/blog/security/TokenBlacklistServiceTest.java`:

```java
package com.example.blog.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TokenBlacklistServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Test
    void blacklistStoresTokenWithTtl() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        TokenBlacklistService service = new TokenBlacklistService(redisTemplate);

        service.blacklist("token-123", Duration.ofMinutes(5));

        verify(valueOperations).set("blacklist:token-123", "revoked", Duration.ofMinutes(5));
    }

    @Test
    void blacklistSkipsAlreadyExpiredTtl() {
        TokenBlacklistService service = new TokenBlacklistService(redisTemplate);

        service.blacklist("token-123", Duration.ZERO);

        verify(redisTemplate, never()).opsForValue();
    }

    @Test
    void isBlacklistedReturnsTrueWhenKeyExists() {
        when(redisTemplate.hasKey("blacklist:token-123")).thenReturn(true);
        TokenBlacklistService service = new TokenBlacklistService(redisTemplate);

        assertThat(service.isBlacklisted("token-123")).isTrue();
    }

    @Test
    void isBlacklistedReturnsFalseWhenKeyMissing() {
        when(redisTemplate.hasKey("blacklist:token-123")).thenReturn(false);
        TokenBlacklistService service = new TokenBlacklistService(redisTemplate);

        assertThat(service.isBlacklisted("token-123")).isFalse();
    }
}
```

- [ ] **Step 7: Run the test to verify it fails**

`cd backend && ./mvnw test -Dtest=TokenBlacklistServiceTest`

Expected: FAIL with "cannot find symbol: class TokenBlacklistService".

- [ ] **Step 8: Implement `TokenBlacklistService`**

`backend/src/main/java/com/example/blog/security/TokenBlacklistService.java`:

```java
package com.example.blog.security;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class TokenBlacklistService {

    private static final String KEY_PREFIX = "blacklist:";

    private final StringRedisTemplate redisTemplate;

    public TokenBlacklistService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void blacklist(String accessToken, Duration ttl) {
        if (ttl.isNegative() || ttl.isZero()) {
            return;
        }
        redisTemplate.opsForValue().set(KEY_PREFIX + accessToken, "revoked", ttl);
    }

    public boolean isBlacklisted(String accessToken) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(KEY_PREFIX + accessToken));
    }
}
```

- [ ] **Step 9: Run the test to verify it passes**

`cd backend && ./mvnw test -Dtest=TokenBlacklistServiceTest`

Expected: PASS (4 tests).

- [ ] **Step 10: Commit**

```bash
git add backend/src/main/resources/application.yaml backend/src/main/java/com/example/blog/security backend/src/test/java/com/example/blog/security
git commit -m "Add JWT and Redis-backed token blacklist services"
```

---

### Task 4: Security wiring — `UserPrincipal`, `CustomUserDetailsService`, `JwtAuthenticationFilter`, `SecurityConfig`

**Files:**
- Create: `backend/src/main/java/com/example/blog/security/UserPrincipal.java`
- Create: `backend/src/main/java/com/example/blog/security/CustomUserDetailsService.java`
- Create: `backend/src/main/java/com/example/blog/security/JwtAuthenticationFilter.java`
- Create: `backend/src/main/java/com/example/blog/security/SecurityConfig.java`
- Test: `backend/src/test/java/com/example/blog/security/CustomUserDetailsServiceTest.java`

**Interfaces:**
- Consumes: `JwtService` (Task 3), `TokenBlacklistService` (Task 3), `UserRepository` (Task 2).
- Produces: a `SecurityFilterChain` bean securing every `/api/**` route except `/api/auth/**`; `PasswordEncoder` and `AuthenticationManager` beans consumed by Task 6's `AuthService`.

- [ ] **Step 1: Write the failing test for `CustomUserDetailsService`**

`backend/src/test/java/com/example/blog/security/CustomUserDetailsServiceTest.java`:

```java
package com.example.blog.security;

import com.example.blog.model.User;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @Test
    void loadsUserAndWrapsInUserPrincipal() {
        User user = new User();
        user.setUsername("alice");
        user.setPassword("hashed");
        user.setRole(Role.READER);
        user.setEnabled(true);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        CustomUserDetailsService service = new CustomUserDetailsService(userRepository);

        UserDetails result = service.loadUserByUsername("alice");

        assertThat(result).isInstanceOf(UserPrincipal.class);
        assertThat(result.getUsername()).isEqualTo("alice");
        assertThat(result.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_READER");
    }

    @Test
    void throwsWhenUserNotFound() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());
        CustomUserDetailsService service = new CustomUserDetailsService(userRepository);

        assertThatThrownBy(() -> service.loadUserByUsername("ghost"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

`cd backend && ./mvnw test -Dtest=CustomUserDetailsServiceTest`

Expected: FAIL with "cannot find symbol: class CustomUserDetailsService".

- [ ] **Step 3: Implement `UserPrincipal`**

`backend/src/main/java/com/example/blog/security/UserPrincipal.java`:

```java
package com.example.blog.security;

import com.example.blog.model.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class UserPrincipal implements UserDetails {

    private final User user;

    public UserPrincipal(User user) {
        this.user = user;
    }

    public User getUser() {
        return user;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
    }

    @Override
    public String getPassword() {
        return user.getPassword();
    }

    @Override
    public String getUsername() {
        return user.getUsername();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return user.isEnabled();
    }
}
```

- [ ] **Step 4: Implement `CustomUserDetailsService`**

`backend/src/main/java/com/example/blog/security/CustomUserDetailsService.java`:

```java
package com.example.blog.security;

import com.example.blog.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return userRepository.findByUsername(username)
                .map(UserPrincipal::new)
                .orElseThrow(() -> new UsernameNotFoundException("No user found with username: " + username));
    }
}
```

- [ ] **Step 5: Run the test to verify it passes**

`cd backend && ./mvnw test -Dtest=CustomUserDetailsServiceTest`

Expected: PASS (2 tests).

- [ ] **Step 6: Implement `JwtAuthenticationFilter`**

`backend/src/main/java/com/example/blog/security/JwtAuthenticationFilter.java`:

```java
package com.example.blog.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final TokenBlacklistService tokenBlacklistService;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            CustomUserDetailsService userDetailsService,
            TokenBlacklistService tokenBlacklistService) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.tokenBlacklistService = tokenBlacklistService;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring("Bearer ".length());
        boolean alreadyAuthenticated = SecurityContextHolder.getContext().getAuthentication() != null;
        if (!alreadyAuthenticated && jwtService.isTokenValid(token) && !tokenBlacklistService.isBlacklisted(token)) {
            String username = jwtService.extractUsername(token);
            UserDetails userDetails = userDetailsService.loadUserByUsername(username);
            var authToken = new UsernamePasswordAuthenticationToken(
                    userDetails, null, userDetails.getAuthorities());
            authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authToken);
        }

        filterChain.doFilter(request, response);
    }
}
```

- [ ] **Step 7: Implement `SecurityConfig`**

`backend/src/main/java/com/example/blog/security/SecurityConfig.java`:

```java
package com.example.blog.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtAuthenticationFilter jwtAuthFilter) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
```

- [ ] **Step 8: Run the full test suite and a context boot to verify the security wiring compiles and doesn't break startup**

Ensure Redis is up (`docker compose up -d cache`), then:

`cd backend && ./mvnw test -Dtest=BlogApplicationTests,CustomUserDetailsServiceTest,JwtServiceTest,TokenBlacklistServiceTest`

Expected: all PASS. `contextLoads` passing here specifically confirms `SecurityFilterChain` and its `JwtAuthenticationFilter` dependency wire up without missing beans.

- [ ] **Step 9: Commit**

```bash
git add backend/src/main/java/com/example/blog/security backend/src/test/java/com/example/blog/security/CustomUserDetailsServiceTest.java
git commit -m "Wire up Spring Security with JWT authentication filter"
```

---

### Task 5: DTOs, mapper, and centralized error handling

**Files:**
- Create: `backend/src/main/java/com/example/blog/dto/RegisterRequest.java`
- Create: `backend/src/main/java/com/example/blog/dto/LoginRequest.java`
- Create: `backend/src/main/java/com/example/blog/dto/RefreshRequest.java`
- Create: `backend/src/main/java/com/example/blog/dto/AuthResponse.java`
- Create: `backend/src/main/java/com/example/blog/dto/UserResponse.java`
- Create: `backend/src/main/java/com/example/blog/mapper/UserMapper.java`
- Create: `backend/src/main/java/com/example/blog/exception/UsernameAlreadyExistsException.java`
- Create: `backend/src/main/java/com/example/blog/exception/EmailAlreadyExistsException.java`
- Create: `backend/src/main/java/com/example/blog/exception/InvalidCredentialsException.java`
- Create: `backend/src/main/java/com/example/blog/exception/InvalidRefreshTokenException.java`
- Create: `backend/src/main/java/com/example/blog/exception/ResourceNotFoundException.java`
- Create: `backend/src/main/java/com/example/blog/exception/AuthorRequestAlreadyPendingException.java`
- Create: `backend/src/main/java/com/example/blog/exception/GlobalExceptionHandler.java`
- Test: `backend/src/test/java/com/example/blog/mapper/UserMapperTest.java`
- Test: `backend/src/test/java/com/example/blog/exception/GlobalExceptionHandlerTest.java`

**Interfaces:**
- Produces: `RegisterRequest(username, email, password)`, `LoginRequest(username, password)`, `RefreshRequest(refreshToken)`, `AuthResponse(accessToken, refreshToken, tokenType, expiresInSeconds)`, `UserResponse(id, username, email, role, createdAt)`, `UserMapper.toResponse(User): UserResponse` — all consumed by Task 6 (`AuthService`) and Task 7 (controllers). Each exception type is consumed by Task 6/8's services and mapped to a status code by `GlobalExceptionHandler`.

- [ ] **Step 1: Write the DTOs**

`backend/src/main/java/com/example/blog/dto/RegisterRequest.java`:

```java
package com.example.blog.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(min = 3, max = 50) String username,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 100) String password) {
}
```

`backend/src/main/java/com/example/blog/dto/LoginRequest.java`:

```java
package com.example.blog.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(@NotBlank String username, @NotBlank String password) {
}
```

`backend/src/main/java/com/example/blog/dto/RefreshRequest.java`:

```java
package com.example.blog.dto;

import jakarta.validation.constraints.NotBlank;

public record RefreshRequest(@NotBlank String refreshToken) {
}
```

`backend/src/main/java/com/example/blog/dto/AuthResponse.java`:

```java
package com.example.blog.dto;

public record AuthResponse(String accessToken, String refreshToken, String tokenType, long expiresInSeconds) {
}
```

`backend/src/main/java/com/example/blog/dto/UserResponse.java`:

```java
package com.example.blog.dto;

import java.time.LocalDateTime;

public record UserResponse(Long id, String username, String email, String role, LocalDateTime createdAt) {
}
```

- [ ] **Step 2: Write the failing test for `UserMapper`**

`backend/src/test/java/com/example/blog/mapper/UserMapperTest.java`:

```java
package com.example.blog.mapper;

import com.example.blog.model.User;
import com.example.blog.model.enums.Role;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class UserMapperTest {

    @Test
    void mapsAllFieldsToResponse() {
        User user = new User();
        user.setId(1L);
        user.setUsername("alice");
        user.setEmail("alice@example.com");
        user.setRole(Role.READER);
        LocalDateTime createdAt = LocalDateTime.of(2026, 1, 1, 10, 0);
        user.setCreatedAt(createdAt);
        UserMapper mapper = new UserMapper();

        var response = mapper.toResponse(user);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.username()).isEqualTo("alice");
        assertThat(response.email()).isEqualTo("alice@example.com");
        assertThat(response.role()).isEqualTo("READER");
        assertThat(response.createdAt()).isEqualTo(createdAt);
    }
}
```

- [ ] **Step 3: Run the test to verify it fails**

`cd backend && ./mvnw test -Dtest=UserMapperTest`

Expected: FAIL with "cannot find symbol: class UserMapper".

- [ ] **Step 4: Implement `UserMapper`**

`backend/src/main/java/com/example/blog/mapper/UserMapper.java`:

```java
package com.example.blog.mapper;

import com.example.blog.dto.UserResponse;
import com.example.blog.model.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole().name(),
                user.getCreatedAt());
    }
}
```

- [ ] **Step 5: Run the test to verify it passes**

`cd backend && ./mvnw test -Dtest=UserMapperTest`

Expected: PASS.

- [ ] **Step 6: Write the exception classes**

`backend/src/main/java/com/example/blog/exception/UsernameAlreadyExistsException.java`:

```java
package com.example.blog.exception;

public class UsernameAlreadyExistsException extends RuntimeException {
    public UsernameAlreadyExistsException(String username) {
        super("Username already in use: " + username);
    }
}
```

`backend/src/main/java/com/example/blog/exception/EmailAlreadyExistsException.java`:

```java
package com.example.blog.exception;

public class EmailAlreadyExistsException extends RuntimeException {
    public EmailAlreadyExistsException(String email) {
        super("Email already in use: " + email);
    }
}
```

`backend/src/main/java/com/example/blog/exception/InvalidCredentialsException.java`:

```java
package com.example.blog.exception;

public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        super("Invalid username or password");
    }
}
```

`backend/src/main/java/com/example/blog/exception/InvalidRefreshTokenException.java`:

```java
package com.example.blog.exception;

public class InvalidRefreshTokenException extends RuntimeException {
    public InvalidRefreshTokenException() {
        super("Refresh token is invalid, expired, or already used");
    }
}
```

`backend/src/main/java/com/example/blog/exception/ResourceNotFoundException.java`:

```java
package com.example.blog.exception;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
```

`backend/src/main/java/com/example/blog/exception/AuthorRequestAlreadyPendingException.java`:

```java
package com.example.blog.exception;

public class AuthorRequestAlreadyPendingException extends RuntimeException {
    public AuthorRequestAlreadyPendingException() {
        super("You already have a pending author request");
    }
}
```

- [ ] **Step 7: Write the failing test for `GlobalExceptionHandler`**

`backend/src/test/java/com/example/blog/exception/GlobalExceptionHandlerTest.java`:

```java
package com.example.blog.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void mapsConflictExceptionTo409() {
        ProblemDetail problem = handler.handleConflict(new UsernameAlreadyExistsException("alice"));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(problem.getDetail()).contains("alice");
    }

    @Test
    void mapsInvalidCredentialsTo401() {
        ProblemDetail problem = handler.handleUnauthorized(new InvalidCredentialsException());

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
    }

    @Test
    void mapsResourceNotFoundTo404() {
        ProblemDetail problem = handler.handleNotFound(new ResourceNotFoundException("Article 5 not found"));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(problem.getDetail()).isEqualTo("Article 5 not found");
    }

    @Test
    void mapsAccessDeniedTo403() {
        ProblemDetail problem = handler.handleAccessDenied(new AccessDeniedException("denied"));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
    }
}
```

- [ ] **Step 8: Run the test to verify it fails**

`cd backend && ./mvnw test -Dtest=GlobalExceptionHandlerTest`

Expected: FAIL with "cannot find symbol: class GlobalExceptionHandler".

- [ ] **Step 9: Implement `GlobalExceptionHandler`**

`backend/src/main/java/com/example/blog/exception/GlobalExceptionHandler.java`:

```java
package com.example.blog.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fieldErrors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(
                error -> fieldErrors.put(error.getField(), error.getDefaultMessage()));
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed");
        problem.setTitle("Invalid request");
        problem.setProperty("fieldErrors", fieldErrors);
        return problem;
    }

    @ExceptionHandler({UsernameAlreadyExistsException.class, EmailAlreadyExistsException.class,
            AuthorRequestAlreadyPendingException.class})
    public ProblemDetail handleConflict(RuntimeException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Conflict");
        return problem;
    }

    @ExceptionHandler({InvalidCredentialsException.class, InvalidRefreshTokenException.class,
            BadCredentialsException.class})
    public ProblemDetail handleUnauthorized(RuntimeException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
        problem.setTitle("Unauthorized");
        return problem;
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Not found");
        return problem;
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN, "You do not have permission to perform this action");
        problem.setTitle("Forbidden");
        return problem;
    }
}
```

- [ ] **Step 10: Run the test to verify it passes**

`cd backend && ./mvnw test -Dtest=GlobalExceptionHandlerTest`

Expected: PASS (4 tests). (`handleValidation` is exercised indirectly by Task 7's controller tests, since building a real `MethodArgumentNotValidException` needs a live MVC request.)

- [ ] **Step 11: Commit**

```bash
git add backend/src/main/java/com/example/blog/dto backend/src/main/java/com/example/blog/mapper backend/src/main/java/com/example/blog/exception backend/src/test/java/com/example/blog/mapper backend/src/test/java/com/example/blog/exception
git commit -m "Add auth DTOs, user mapper, and RFC 7807 error handling"
```

---

### Task 6: `AuthService` — register, login, refresh, logout

**Files:**
- Create: `backend/src/main/java/com/example/blog/service/AuthService.java`
- Test: `backend/src/test/java/com/example/blog/service/AuthServiceTest.java`

**Interfaces:**
- Consumes: `UserRepository`, `RefreshTokenRepository` (Task 2); `PasswordEncoder` (Task 4); `JwtService`, `TokenBlacklistService` (Task 3); `RegisterRequest`, `LoginRequest`, `RefreshRequest`, `AuthResponse` (Task 5); throws `UsernameAlreadyExistsException`, `EmailAlreadyExistsException`, `InvalidCredentialsException`, `InvalidRefreshTokenException` (Task 5).
- Produces: `AuthService.register(RegisterRequest): AuthResponse`, `login(LoginRequest): AuthResponse`, `refresh(RefreshRequest): AuthResponse`, `logout(String accessToken, RefreshRequest): void` — consumed by Task 7's `AuthController`.

- [ ] **Step 1: Write the failing test**

`backend/src/test/java/com/example/blog/service/AuthServiceTest.java`:

```java
package com.example.blog.service;

import com.example.blog.dto.LoginRequest;
import com.example.blog.dto.RefreshRequest;
import com.example.blog.dto.RegisterRequest;
import com.example.blog.exception.EmailAlreadyExistsException;
import com.example.blog.exception.InvalidCredentialsException;
import com.example.blog.exception.InvalidRefreshTokenException;
import com.example.blog.exception.UsernameAlreadyExistsException;
import com.example.blog.model.RefreshToken;
import com.example.blog.model.User;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.RefreshTokenRepository;
import com.example.blog.repository.UserRepository;
import com.example.blog.security.JwtService;
import com.example.blog.security.TokenBlacklistService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private TokenBlacklistService tokenBlacklistService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                userRepository, refreshTokenRepository, passwordEncoder,
                jwtService, tokenBlacklistService, 30);
    }

    @Test
    void registerCreatesReaderAndReturnsTokens() {
        RegisterRequest request = new RegisterRequest("alice", "alice@example.com", "password123");
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(jwtService.generateAccessToken(any(User.class))).thenReturn("access-token");
        when(jwtService.generateRawRefreshToken()).thenReturn("raw-refresh-token");
        when(jwtService.hashToken("raw-refresh-token")).thenReturn("hashed-refresh-token");
        when(jwtService.getAccessTokenTtlSeconds()).thenReturn(900L);

        var response = authService.register(request);

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isEqualTo("raw-refresh-token");
        verify(userRepository).save(argThat(user -> user.getRole() == Role.READER && user.getUsername().equals("alice")));
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void registerRejectsDuplicateUsername() {
        when(userRepository.existsByUsername("alice")).thenReturn(true);
        RegisterRequest request = new RegisterRequest("alice", "alice@example.com", "password123");

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(UsernameAlreadyExistsException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(true);
        RegisterRequest request = new RegisterRequest("alice", "alice@example.com", "password123");

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(EmailAlreadyExistsException.class);
    }

    @Test
    void loginSucceedsWithValidCredentials() {
        User user = new User();
        user.setUsername("alice");
        user.setPassword("hashed");
        user.setRole(Role.READER);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hashed")).thenReturn(true);
        when(jwtService.generateAccessToken(user)).thenReturn("access-token");
        when(jwtService.generateRawRefreshToken()).thenReturn("raw-refresh-token");
        when(jwtService.hashToken("raw-refresh-token")).thenReturn("hashed-refresh-token");
        when(jwtService.getAccessTokenTtlSeconds()).thenReturn(900L);

        var response = authService.login(new LoginRequest("alice", "password123"));

        assertThat(response.accessToken()).isEqualTo("access-token");
    }

    @Test
    void loginRejectsWrongPassword() {
        User user = new User();
        user.setUsername("alice");
        user.setPassword("hashed");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice", "wrong")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginRejectsUnknownUsername() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("ghost", "password123")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void refreshRotatesTokenAndRevokesOldOne() {
        User user = new User();
        user.setUsername("alice");
        user.setRole(Role.READER);
        RefreshToken stored = new RefreshToken();
        stored.setUser(user);
        stored.setTokenHash("old-hash");
        stored.setRevoked(false);
        stored.setExpiresAt(LocalDateTime.now().plusDays(1));
        when(jwtService.hashToken("raw-old-token")).thenReturn("old-hash");
        when(refreshTokenRepository.findByTokenHash("old-hash")).thenReturn(Optional.of(stored));
        when(jwtService.generateAccessToken(user)).thenReturn("new-access-token");
        when(jwtService.generateRawRefreshToken()).thenReturn("raw-new-token");
        when(jwtService.hashToken("raw-new-token")).thenReturn("new-hash");
        when(jwtService.getAccessTokenTtlSeconds()).thenReturn(900L);

        var response = authService.refresh(new RefreshRequest("raw-old-token"));

        assertThat(response.accessToken()).isEqualTo("new-access-token");
        assertThat(stored.isRevoked()).isTrue();
        verify(refreshTokenRepository).save(stored);
    }

    @Test
    void refreshRejectsUnknownToken() {
        when(jwtService.hashToken("bad-token")).thenReturn("bad-hash");
        when(refreshTokenRepository.findByTokenHash("bad-hash")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("bad-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void refreshRejectsAlreadyRevokedToken() {
        RefreshToken stored = new RefreshToken();
        stored.setRevoked(true);
        stored.setExpiresAt(LocalDateTime.now().plusDays(1));
        when(jwtService.hashToken("used-token")).thenReturn("used-hash");
        when(refreshTokenRepository.findByTokenHash("used-hash")).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("used-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void refreshRejectsExpiredToken() {
        RefreshToken stored = new RefreshToken();
        stored.setRevoked(false);
        stored.setExpiresAt(LocalDateTime.now().minusDays(1));
        when(jwtService.hashToken("expired-token")).thenReturn("expired-hash");
        when(refreshTokenRepository.findByTokenHash("expired-hash")).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("expired-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void logoutRevokesRefreshTokenAndBlacklistsAccessToken() {
        RefreshToken stored = new RefreshToken();
        stored.setRevoked(false);
        when(jwtService.hashToken("raw-token")).thenReturn("hash");
        when(refreshTokenRepository.findByTokenHash("hash")).thenReturn(Optional.of(stored));
        when(jwtService.isTokenValid("access-token")).thenReturn(true);
        when(jwtService.extractExpiration("access-token"))
                .thenReturn(Date.from(LocalDateTime.now().plusMinutes(10)
                        .atZone(java.time.ZoneId.systemDefault()).toInstant()));

        authService.logout("access-token", new RefreshRequest("raw-token"));

        assertThat(stored.isRevoked()).isTrue();
        verify(tokenBlacklistService).blacklist(eq("access-token"), any());
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

`cd backend && ./mvnw test -Dtest=AuthServiceTest`

Expected: FAIL with "cannot find symbol: class AuthService".

- [ ] **Step 3: Implement `AuthService`**

`backend/src/main/java/com/example/blog/service/AuthService.java`:

```java
package com.example.blog.service;

import com.example.blog.dto.AuthResponse;
import com.example.blog.dto.LoginRequest;
import com.example.blog.dto.RefreshRequest;
import com.example.blog.dto.RegisterRequest;
import com.example.blog.exception.EmailAlreadyExistsException;
import com.example.blog.exception.InvalidCredentialsException;
import com.example.blog.exception.InvalidRefreshTokenException;
import com.example.blog.exception.UsernameAlreadyExistsException;
import com.example.blog.model.RefreshToken;
import com.example.blog.model.User;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.RefreshTokenRepository;
import com.example.blog.repository.UserRepository;
import com.example.blog.security.JwtService;
import com.example.blog.security.TokenBlacklistService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TokenBlacklistService tokenBlacklistService;
    private final long refreshTokenTtlDays;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            TokenBlacklistService tokenBlacklistService,
            @Value("${app.jwt.refresh-token-ttl-days}") long refreshTokenTtlDays) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.tokenBlacklistService = tokenBlacklistService;
        this.refreshTokenTtlDays = refreshTokenTtlDays;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new UsernameAlreadyExistsException(request.username());
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new EmailAlreadyExistsException(request.email());
        }

        User user = new User();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(Role.READER);
        user.setEnabled(true);
        userRepository.save(user);

        return issueTokens(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.username())
                .orElseThrow(InvalidCredentialsException::new);
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new InvalidCredentialsException();
        }
        return issueTokens(user);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        String tokenHash = jwtService.hashToken(request.refreshToken());
        RefreshToken storedToken = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(InvalidRefreshTokenException::new);

        if (storedToken.isRevoked() || storedToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new InvalidRefreshTokenException();
        }

        storedToken.setRevoked(true);
        refreshTokenRepository.save(storedToken);

        return issueTokens(storedToken.getUser());
    }

    @Transactional
    public void logout(String accessToken, RefreshRequest request) {
        String tokenHash = jwtService.hashToken(request.refreshToken());
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
            token.setRevoked(true);
            refreshTokenRepository.save(token);
        });

        if (jwtService.isTokenValid(accessToken)) {
            Duration remaining = Duration.between(LocalDateTime.now(), toLocalDateTime(jwtService.extractExpiration(accessToken)));
            tokenBlacklistService.blacklist(accessToken, remaining);
        }
    }

    private AuthResponse issueTokens(User user) {
        String accessToken = jwtService.generateAccessToken(user);
        String rawRefreshToken = jwtService.generateRawRefreshToken();

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setTokenHash(jwtService.hashToken(rawRefreshToken));
        refreshToken.setExpiresAt(LocalDateTime.now().plusDays(refreshTokenTtlDays));
        refreshToken.setRevoked(false);
        refreshTokenRepository.save(refreshToken);

        return new AuthResponse(accessToken, rawRefreshToken, "Bearer", jwtService.getAccessTokenTtlSeconds());
    }

    private LocalDateTime toLocalDateTime(Date date) {
        return LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

`cd backend && ./mvnw test -Dtest=AuthServiceTest`

Expected: PASS (11 tests).

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/example/blog/service/AuthService.java backend/src/test/java/com/example/blog/service/AuthServiceTest.java
git commit -m "Add AuthService: register, login, refresh, logout"
```

---

### Task 7: `AuthController` and `UserController`

**Files:**
- Create: `backend/src/main/java/com/example/blog/controller/AuthController.java`
- Create: `backend/src/main/java/com/example/blog/controller/UserController.java`
- Test: `backend/src/test/java/com/example/blog/controller/AuthControllerTest.java`
- Test: `backend/src/test/java/com/example/blog/controller/UserControllerTest.java`

**Interfaces:**
- Consumes: `AuthService` (Task 6); `UserRepository`, `UserMapper` (Tasks 2/5).
- Produces: `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/refresh`, `POST /api/auth/logout`, `GET /api/users/me`.

- [ ] **Step 1: Write the failing tests**

`backend/src/test/java/com/example/blog/controller/AuthControllerTest.java`:

```java
package com.example.blog.controller;

import com.example.blog.dto.AuthResponse;
import com.example.blog.dto.LoginRequest;
import com.example.blog.dto.RefreshRequest;
import com.example.blog.dto.RegisterRequest;
import com.example.blog.exception.InvalidCredentialsException;
import com.example.blog.exception.UsernameAlreadyExistsException;
import com.example.blog.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthService authService;

    @Test
    void registerReturns201WithTokens() throws Exception {
        when(authService.register(any())).thenReturn(
                new AuthResponse("access-token", "refresh-token", "Bearer", 900));

        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                new RegisterRequest("alice", "alice@example.com", "password123"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").value("access-token"))
                .andExpect(jsonPath("$.refreshToken").value("refresh-token"));
    }

    @Test
    void registerRejectsBlankUsernameWith400() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                new RegisterRequest("", "alice@example.com", "password123"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registerReturns409OnDuplicateUsername() throws Exception {
        when(authService.register(any())).thenThrow(new UsernameAlreadyExistsException("alice"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                new RegisterRequest("alice", "alice@example.com", "password123"))))
                .andExpect(status().isConflict());
    }

    @Test
    void loginReturns200WithTokens() throws Exception {
        when(authService.login(any())).thenReturn(
                new AuthResponse("access-token", "refresh-token", "Bearer", 900));

        mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new LoginRequest("alice", "password123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-token"));
    }

    @Test
    void loginReturns401OnInvalidCredentials() throws Exception {
        when(authService.login(any())).thenThrow(new InvalidCredentialsException());

        mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new LoginRequest("alice", "wrong"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshReturns200WithNewTokens() throws Exception {
        when(authService.refresh(any())).thenReturn(
                new AuthResponse("new-access-token", "new-refresh-token", "Bearer", 900));

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new RefreshRequest("old-refresh-token"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("new-access-token"));
    }

    @Test
    void logoutReturns204() throws Exception {
        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer access-token")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new RefreshRequest("refresh-token"))))
                .andExpect(status().isNoContent());
    }
}
```

`backend/src/test/java/com/example/blog/controller/UserControllerTest.java`:

```java
package com.example.blog.controller;

import com.example.blog.dto.UserResponse;
import com.example.blog.mapper.UserMapper;
import com.example.blog.model.User;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@AutoConfigureMockMvc(addFilters = false)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private UserMapper userMapper;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void meReturnsCurrentUser() throws Exception {
        User user = new User();
        user.setId(1L);
        user.setUsername("alice");
        user.setRole(Role.READER);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice", null, List.of()));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(userMapper.toResponse(user)).thenReturn(
                new UserResponse(1L, "alice", "alice@example.com", "READER", LocalDateTime.now()));

        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"));
    }

    @Test
    void meReturns404WhenUserMissing() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("ghost", null, List.of()));
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isNotFound());
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

`cd backend && ./mvnw test -Dtest=AuthControllerTest,UserControllerTest`

Expected: FAIL — `AuthController`/`UserController` do not exist yet.

- [ ] **Step 3: Implement `AuthController`**

`backend/src/main/java/com/example/blog/controller/AuthController.java`:

```java
package com.example.blog.controller;

import com.example.blog.dto.AuthResponse;
import com.example.blog.dto.LoginRequest;
import com.example.blog.dto.RefreshRequest;
import com.example.blog.dto.RegisterRequest;
import com.example.blog.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(
            @RequestHeader("Authorization") String authorizationHeader,
            @Valid @RequestBody RefreshRequest request) {
        String accessToken = authorizationHeader.replaceFirst("^Bearer ", "");
        authService.logout(accessToken, request);
    }
}
```

- [ ] **Step 4: Implement `UserController`**

`backend/src/main/java/com/example/blog/controller/UserController.java`:

```java
package com.example.blog.controller;

import com.example.blog.dto.UserResponse;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.UserMapper;
import com.example.blog.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    public UserController(UserRepository userRepository, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
    }

    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        var user = userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found"));
        return userMapper.toResponse(user);
    }
}
```

- [ ] **Step 5: Run the tests to verify they pass**

`cd backend && ./mvnw test -Dtest=AuthControllerTest,UserControllerTest`

Expected: PASS (8 tests total).

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/com/example/blog/controller/AuthController.java backend/src/main/java/com/example/blog/controller/UserController.java backend/src/test/java/com/example/blog/controller/AuthControllerTest.java backend/src/test/java/com/example/blog/controller/UserControllerTest.java
git commit -m "Add auth and current-user endpoints"
```

---

### Task 8: `AuthorRequestService`

**Files:**
- Create: `backend/src/main/java/com/example/blog/dto/AuthorRequestCreateRequest.java`
- Create: `backend/src/main/java/com/example/blog/dto/AuthorRequestResponse.java`
- Create: `backend/src/main/java/com/example/blog/mapper/AuthorRequestMapper.java`
- Create: `backend/src/main/java/com/example/blog/service/AuthorRequestService.java`
- Test: `backend/src/test/java/com/example/blog/service/AuthorRequestServiceTest.java`

**Interfaces:**
- Consumes: `AuthorRequestRepository`, `UserRepository` (Task 2); throws `AuthorRequestAlreadyPendingException`, `ResourceNotFoundException` (Task 5).
- Produces: `AuthorRequestCreateRequest(motivation)`, `AuthorRequestResponse(id, username, status, motivation, createdAt, reviewedAt)`, `AuthorRequestMapper.toResponse(AuthorRequest): AuthorRequestResponse`, `AuthorRequestService.submit(String username, AuthorRequestCreateRequest): AuthorRequestResponse`, `listPending(): List<AuthorRequestResponse>`, `approve(Long, String adminUsername): AuthorRequestResponse`, `reject(Long, String adminUsername): AuthorRequestResponse` — consumed by Task 9's `AuthorRequestController`.

- [ ] **Step 1: Write the DTOs and mapper**

`backend/src/main/java/com/example/blog/dto/AuthorRequestCreateRequest.java`:

```java
package com.example.blog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AuthorRequestCreateRequest(@NotBlank @Size(max = 1000) String motivation) {
}
```

`backend/src/main/java/com/example/blog/dto/AuthorRequestResponse.java`:

```java
package com.example.blog.dto;

import java.time.LocalDateTime;

public record AuthorRequestResponse(
        Long id,
        String username,
        String status,
        String motivation,
        LocalDateTime createdAt,
        LocalDateTime reviewedAt) {
}
```

`backend/src/main/java/com/example/blog/mapper/AuthorRequestMapper.java`:

```java
package com.example.blog.mapper;

import com.example.blog.dto.AuthorRequestResponse;
import com.example.blog.model.AuthorRequest;
import org.springframework.stereotype.Component;

@Component
public class AuthorRequestMapper {

    public AuthorRequestResponse toResponse(AuthorRequest request) {
        return new AuthorRequestResponse(
                request.getId(),
                request.getUser().getUsername(),
                request.getStatus().name(),
                request.getMotivation(),
                request.getCreatedAt(),
                request.getReviewedAt());
    }
}
```

- [ ] **Step 2: Write the failing test**

`backend/src/test/java/com/example/blog/service/AuthorRequestServiceTest.java`:

```java
package com.example.blog.service;

import com.example.blog.dto.AuthorRequestCreateRequest;
import com.example.blog.exception.AuthorRequestAlreadyPendingException;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.AuthorRequestMapper;
import com.example.blog.model.AuthorRequest;
import com.example.blog.model.User;
import com.example.blog.model.enums.AuthorRequestStatus;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.AuthorRequestRepository;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthorRequestServiceTest {

    @Mock private AuthorRequestRepository authorRequestRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuthorRequestMapper authorRequestMapper;

    private AuthorRequestService service;

    @BeforeEach
    void setUp() {
        service = new AuthorRequestService(authorRequestRepository, userRepository, authorRequestMapper);
    }

    @Test
    void submitCreatesPendingRequest() {
        User user = new User();
        user.setId(1L);
        user.setUsername("alice");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(authorRequestRepository.existsByUserIdAndStatus(1L, AuthorRequestStatus.PENDING)).thenReturn(false);
        when(authorRequestMapper.toResponse(any())).thenReturn(null);

        service.submit("alice", new AuthorRequestCreateRequest("I love writing"));

        verify(authorRequestRepository).save(argThat(request ->
                request.getStatus() == AuthorRequestStatus.PENDING
                        && request.getMotivation().equals("I love writing")));
    }

    @Test
    void submitRejectsWhenAlreadyPending() {
        User user = new User();
        user.setId(1L);
        user.setUsername("alice");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(authorRequestRepository.existsByUserIdAndStatus(1L, AuthorRequestStatus.PENDING)).thenReturn(true);

        assertThatThrownBy(() -> service.submit("alice", new AuthorRequestCreateRequest("again")))
                .isInstanceOf(AuthorRequestAlreadyPendingException.class);
        verify(authorRequestRepository, never()).save(any());
    }

    @Test
    void submitRejectsUnknownUser() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.submit("ghost", new AuthorRequestCreateRequest("motivation")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void approvePromotesUserToAuthor() {
        User requester = new User();
        requester.setId(1L);
        requester.setRole(Role.READER);
        AuthorRequest request = new AuthorRequest();
        request.setId(10L);
        request.setUser(requester);
        request.setStatus(AuthorRequestStatus.PENDING);
        User admin = new User();
        admin.setUsername("admin");
        when(authorRequestRepository.findById(10L)).thenReturn(Optional.of(request));
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(authorRequestMapper.toResponse(request)).thenReturn(null);

        service.approve(10L, "admin");

        assertThat(requester.getRole()).isEqualTo(Role.AUTHOR);
        assertThat(request.getStatus()).isEqualTo(AuthorRequestStatus.APPROVED);
        assertThat(request.getReviewedBy()).isEqualTo(admin);
    }

    @Test
    void rejectLeavesUserRoleUnchanged() {
        User requester = new User();
        requester.setRole(Role.READER);
        AuthorRequest request = new AuthorRequest();
        request.setId(10L);
        request.setUser(requester);
        request.setStatus(AuthorRequestStatus.PENDING);
        User admin = new User();
        admin.setUsername("admin");
        when(authorRequestRepository.findById(10L)).thenReturn(Optional.of(request));
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(authorRequestMapper.toResponse(request)).thenReturn(null);

        service.reject(10L, "admin");

        assertThat(requester.getRole()).isEqualTo(Role.READER);
        assertThat(request.getStatus()).isEqualTo(AuthorRequestStatus.REJECTED);
    }

    @Test
    void listPendingMapsAllResults() {
        when(authorRequestRepository.findByStatus(AuthorRequestStatus.PENDING))
                .thenReturn(List.of(new AuthorRequest(), new AuthorRequest()));
        when(authorRequestMapper.toResponse(any())).thenReturn(null);

        List<?> result = service.listPending();

        assertThat(result).hasSize(2);
    }
}
```

- [ ] **Step 3: Run the test to verify it fails**

`cd backend && ./mvnw test -Dtest=AuthorRequestServiceTest`

Expected: FAIL with "cannot find symbol: class AuthorRequestService".

- [ ] **Step 4: Implement `AuthorRequestService`**

`backend/src/main/java/com/example/blog/service/AuthorRequestService.java`:

```java
package com.example.blog.service;

import com.example.blog.dto.AuthorRequestCreateRequest;
import com.example.blog.dto.AuthorRequestResponse;
import com.example.blog.exception.AuthorRequestAlreadyPendingException;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.AuthorRequestMapper;
import com.example.blog.model.AuthorRequest;
import com.example.blog.model.User;
import com.example.blog.model.enums.AuthorRequestStatus;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.AuthorRequestRepository;
import com.example.blog.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AuthorRequestService {

    private final AuthorRequestRepository authorRequestRepository;
    private final UserRepository userRepository;
    private final AuthorRequestMapper authorRequestMapper;

    public AuthorRequestService(
            AuthorRequestRepository authorRequestRepository,
            UserRepository userRepository,
            AuthorRequestMapper authorRequestMapper) {
        this.authorRequestRepository = authorRequestRepository;
        this.userRepository = userRepository;
        this.authorRequestMapper = authorRequestMapper;
    }

    @Transactional
    public AuthorRequestResponse submit(String username, AuthorRequestCreateRequest request) {
        User user = findUserOrThrow(username);
        if (authorRequestRepository.existsByUserIdAndStatus(user.getId(), AuthorRequestStatus.PENDING)) {
            throw new AuthorRequestAlreadyPendingException();
        }

        AuthorRequest authorRequest = new AuthorRequest();
        authorRequest.setUser(user);
        authorRequest.setMotivation(request.motivation());
        authorRequest.setStatus(AuthorRequestStatus.PENDING);
        authorRequestRepository.save(authorRequest);

        return authorRequestMapper.toResponse(authorRequest);
    }

    public List<AuthorRequestResponse> listPending() {
        return authorRequestRepository.findByStatus(AuthorRequestStatus.PENDING).stream()
                .map(authorRequestMapper::toResponse)
                .toList();
    }

    @Transactional
    public AuthorRequestResponse approve(Long requestId, String adminUsername) {
        AuthorRequest request = findRequestOrThrow(requestId);
        User admin = findUserOrThrow(adminUsername);

        request.getUser().setRole(Role.AUTHOR);
        request.setStatus(AuthorRequestStatus.APPROVED);
        request.setReviewedBy(admin);
        request.setReviewedAt(LocalDateTime.now());
        authorRequestRepository.save(request);

        return authorRequestMapper.toResponse(request);
    }

    @Transactional
    public AuthorRequestResponse reject(Long requestId, String adminUsername) {
        AuthorRequest request = findRequestOrThrow(requestId);
        User admin = findUserOrThrow(adminUsername);

        request.setStatus(AuthorRequestStatus.REJECTED);
        request.setReviewedBy(admin);
        request.setReviewedAt(LocalDateTime.now());
        authorRequestRepository.save(request);

        return authorRequestMapper.toResponse(request);
    }

    private User findUserOrThrow(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    private AuthorRequest findRequestOrThrow(Long requestId) {
        return authorRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Author request not found: " + requestId));
    }
}
```

- [ ] **Step 5: Run the test to verify it passes**

`cd backend && ./mvnw test -Dtest=AuthorRequestServiceTest`

Expected: PASS (6 tests).

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/com/example/blog/dto/AuthorRequestCreateRequest.java backend/src/main/java/com/example/blog/dto/AuthorRequestResponse.java backend/src/main/java/com/example/blog/mapper/AuthorRequestMapper.java backend/src/main/java/com/example/blog/service/AuthorRequestService.java backend/src/test/java/com/example/blog/service/AuthorRequestServiceTest.java
git commit -m "Add author request workflow service"
```

---

### Task 9: `AuthorRequestController`

**Files:**
- Create: `backend/src/main/java/com/example/blog/controller/AuthorRequestController.java`
- Test: `backend/src/test/java/com/example/blog/controller/AuthorRequestControllerTest.java`

**Interfaces:**
- Consumes: `AuthorRequestService` (Task 8).
- Produces: `POST /api/author-requests`, `GET /api/author-requests`, `PATCH /api/author-requests/{id}/approve`, `PATCH /api/author-requests/{id}/reject`.

- [ ] **Step 1: Write the failing test**

`backend/src/test/java/com/example/blog/controller/AuthorRequestControllerTest.java`:

```java
package com.example.blog.controller;

import com.example.blog.dto.AuthorRequestCreateRequest;
import com.example.blog.dto.AuthorRequestResponse;
import com.example.blog.service.AuthorRequestService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthorRequestController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthorRequestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthorRequestService authorRequestService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void submitReturns201() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice", null, List.of()));
        when(authorRequestService.submit(eq("alice"), any())).thenReturn(
                new AuthorRequestResponse(1L, "alice", "PENDING", "motivation", LocalDateTime.now(), null));

        mockMvc.perform(post("/api/author-requests")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new AuthorRequestCreateRequest("motivation"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void submitRejectsBlankMotivation() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice", null, List.of()));

        mockMvc.perform(post("/api/author-requests")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new AuthorRequestCreateRequest(""))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listPendingReturnsAll() throws Exception {
        when(authorRequestService.listPending()).thenReturn(List.of(
                new AuthorRequestResponse(1L, "alice", "PENDING", "motivation", LocalDateTime.now(), null)));

        mockMvc.perform(get("/api/author-requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("alice"));
    }

    @Test
    void approveReturnsUpdatedRequest() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin", null, List.of()));
        when(authorRequestService.approve(1L, "admin")).thenReturn(
                new AuthorRequestResponse(1L, "alice", "APPROVED", "motivation", LocalDateTime.now(), LocalDateTime.now()));

        mockMvc.perform(patch("/api/author-requests/1/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void rejectReturnsUpdatedRequest() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin", null, List.of()));
        when(authorRequestService.reject(1L, "admin")).thenReturn(
                new AuthorRequestResponse(1L, "alice", "REJECTED", "motivation", LocalDateTime.now(), LocalDateTime.now()));

        mockMvc.perform(patch("/api/author-requests/1/reject"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

`cd backend && ./mvnw test -Dtest=AuthorRequestControllerTest`

Expected: FAIL — `AuthorRequestController` does not exist yet.

- [ ] **Step 3: Implement `AuthorRequestController`**

`backend/src/main/java/com/example/blog/controller/AuthorRequestController.java`:

```java
package com.example.blog.controller;

import com.example.blog.dto.AuthorRequestCreateRequest;
import com.example.blog.dto.AuthorRequestResponse;
import com.example.blog.service.AuthorRequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/author-requests")
public class AuthorRequestController {

    private final AuthorRequestService authorRequestService;

    public AuthorRequestController(AuthorRequestService authorRequestService) {
        this.authorRequestService = authorRequestService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('READER')")
    public AuthorRequestResponse submit(
            Authentication authentication,
            @Valid @RequestBody AuthorRequestCreateRequest request) {
        return authorRequestService.submit(authentication.getName(), request);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<AuthorRequestResponse> listPending() {
        return authorRequestService.listPending();
    }

    @PatchMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public AuthorRequestResponse approve(@PathVariable Long id, Authentication authentication) {
        return authorRequestService.approve(id, authentication.getName());
    }

    @PatchMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public AuthorRequestResponse reject(@PathVariable Long id, Authentication authentication) {
        return authorRequestService.reject(id, authentication.getName());
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

`cd backend && ./mvnw test -Dtest=AuthorRequestControllerTest`

Expected: PASS (5 tests).

- [ ] **Step 5: Run the full test suite**

`cd backend && ./mvnw test`

Expected: all tests across every task PASS.

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/com/example/blog/controller/AuthorRequestController.java backend/src/test/java/com/example/blog/controller/AuthorRequestControllerTest.java
git commit -m "Add author request endpoints"
```

---

### Task 10: Manual end-to-end verification (real security enforcement, real DB, real Redis)

This task has no new production code — it exercises the whole Phase 1 slice together (register → login → access a protected route → submit an author request → admin approves it → refresh → logout → blacklisted token is rejected), which is exactly the part unit/slice tests in Tasks 1-9 deliberately didn't cover (the real `SecurityFilterChain`, real `@PreAuthorize` enforcement, real Oracle + Redis).

**Files:** none (verification only).

- [ ] **Step 1: Start the full stack**

```bash
docker compose up -d
cd backend && ./mvnw spring-boot:run
```

Wait for `Started BlogApplication` in the logs.

- [ ] **Step 2: Register a reader and confirm the token pair**

```bash
curl -s -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"alice","email":"alice@example.com","password":"password123"}'
```

Expected: HTTP 201, JSON body with `accessToken`, `refreshToken`, `tokenType: "Bearer"`.

- [ ] **Step 3: Confirm the protected `/api/users/me` route rejects anonymous access and accepts the token**

```bash
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/api/users/me
# expect: 401 or 403

ACCESS_TOKEN=<paste accessToken from step 2>
curl -s http://localhost:8080/api/users/me -H "Authorization: Bearer $ACCESS_TOKEN"
```

Expected: first call is unauthorized; second returns `{"username":"alice","role":"READER",...}`.

- [ ] **Step 4: Submit an author request as alice, confirm a READER can but re-submitting is rejected**

```bash
curl -s -X POST http://localhost:8080/api/author-requests \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"motivation":"I want to publish my travel journal"}'

curl -s -o /dev/null -w "%{http_code}\n" -X POST http://localhost:8080/api/author-requests \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"motivation":"again"}'
```

Expected: first call returns 201 with `status: "PENDING"`; second returns 409 (already pending).

- [ ] **Step 5: Confirm a READER cannot list or approve author requests (RBAC enforcement)**

```bash
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/api/author-requests \
  -H "Authorization: Bearer $ACCESS_TOKEN"
```

Expected: 403 (only `ADMIN` may list).

- [ ] **Step 6: Create an admin directly in the database to approve the request**

There's no admin-creation endpoint yet (out of scope for Phase 1 — the first admin is provisioned operationally). Insert one manually for this smoke test:

```bash
docker compose exec database sqlplus blog_admin/BlogSecret2026!@//localhost:1521/BLOG_DB
```

```sql
INSERT INTO users (username, email, password, role, enabled, created_at, updated_at)
VALUES ('root_admin', 'admin@example.com',
  '$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5L9DkjP4vqvVv4qhZ5C9V.oMDy6.a',
  'ADMIN', 1, SYSTIMESTAMP, SYSTIMESTAMP);
COMMIT;
```

(That hash is BCrypt for the plaintext password `admin123`, generated with the same `BCryptPasswordEncoder` the app uses — safe for a local dev smoke test only.)

- [ ] **Step 7: Log in as the admin, list pending requests, approve alice's**

```bash
ADMIN_TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"root_admin","password":"admin123"}' | python3 -c "import sys,json;print(json.load(sys.stdin)['accessToken'])")

curl -s http://localhost:8080/api/author-requests -H "Authorization: Bearer $ADMIN_TOKEN"

curl -s -X PATCH http://localhost:8080/api/author-requests/1/approve -H "Authorization: Bearer $ADMIN_TOKEN"
```

Expected: list shows alice's pending request; approve returns `status: "APPROVED"`.

- [ ] **Step 8: Confirm alice is now an AUTHOR**

```bash
curl -s http://localhost:8080/api/users/me -H "Authorization: Bearer $ACCESS_TOKEN"
```

Expected: still shows `"role":"READER"` — the access token was minted before the promotion, so it still carries the old role claim. Log in again to get a fresh token:

```bash
curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"alice","password":"password123"}'
```

Expected: a fresh `accessToken` whose decoded payload (e.g. paste into jwt.io) shows `"role":"AUTHOR"`.

- [ ] **Step 9: Confirm refresh rotation and logout blacklisting**

```bash
REFRESH_TOKEN=<paste refreshToken from step 2's response>
curl -s -X POST http://localhost:8080/api/auth/refresh \
  -H "Content-Type: application/json" \
  -d "{\"refreshToken\":\"$REFRESH_TOKEN\"}"
# expect: 200 with a brand-new access/refresh pair

curl -s -o /dev/null -w "%{http_code}\n" -X POST http://localhost:8080/api/auth/refresh \
  -H "Content-Type: application/json" \
  -d "{\"refreshToken\":\"$REFRESH_TOKEN\"}"
# expect: 401 — the same refresh token cannot be used twice

curl -s -X POST http://localhost:8080/api/auth/logout \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"refreshToken\":\"$REFRESH_TOKEN\"}"
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/api/users/me \
  -H "Authorization: Bearer $ACCESS_TOKEN"
# expect: 401 — the blacklisted access token is rejected even though it hasn't expired yet
```

- [ ] **Step 10: Tear down**

```bash
docker compose down
```

- [ ] **Step 11: Final commit and push**

If Steps 2-9 all matched expectations, there's nothing left to change — this task is verification-only. If anything didn't match, fix the relevant task's code first, re-run its unit tests, then re-run this task from Step 1.

```bash
git push origin main
```
