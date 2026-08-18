package com.example.blog.controller;

import com.example.blog.dto.ArticleSummaryResponse;
import com.example.blog.dto.AuthorProfileResponse;
import com.example.blog.dto.SeriesResponse;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.security.JwtAuthenticationFilter;
import com.example.blog.service.AuthorProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthorController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class AuthorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthorProfileService authorProfileService;

    @Test
    void getProfileReturnsAuthorFieldsWithoutAuth() throws Exception {
        when(authorProfileService.getProfile("alice")).thenReturn(
                new AuthorProfileResponse(1L, "alice", "Alice A.", "Writer", null, LocalDateTime.now()));

        mockMvc.perform(get("/api/authors/alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Alice A."));
    }

    @Test
    void listArticlesReturnsPageWithoutAuth() throws Exception {
        when(authorProfileService.listArticles(eq("alice"), any())).thenReturn(new PageImpl<>(List.of(
                new ArticleSummaryResponse(1L, "Title", "title", null, null, ArticleStatus.PUBLISHED,
                        2L, "alice", null, null, Set.of(), null, LocalDateTime.now(), LocalDateTime.now()))));

        mockMvc.perform(get("/api/authors/alice/articles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].authorUsername").value("alice"));
    }

    @Test
    void listSeriesReturnsPageWithoutAuth() throws Exception {
        when(authorProfileService.listSeries(eq("alice"), any())).thenReturn(new PageImpl<>(List.of(
                new SeriesResponse(1L, "Chapters", "chapters", "desc", 2L, LocalDateTime.now()))));

        mockMvc.perform(get("/api/authors/alice/series"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].slug").value("chapters"));
    }
}
