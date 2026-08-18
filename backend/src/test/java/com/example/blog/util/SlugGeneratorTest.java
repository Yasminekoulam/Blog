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
