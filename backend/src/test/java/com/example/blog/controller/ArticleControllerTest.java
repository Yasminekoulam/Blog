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
