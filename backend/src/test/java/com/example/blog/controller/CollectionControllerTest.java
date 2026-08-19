package com.example.blog.controller;

import com.example.blog.dto.ArticleSummaryResponse;
import com.example.blog.dto.CollectionCreateRequest;
import com.example.blog.dto.CollectionResponse;
import com.example.blog.dto.CollectionUpdateRequest;
import com.example.blog.model.enums.ArticleStatus;
import com.example.blog.security.JwtAuthenticationFilter;
import com.example.blog.service.CollectionService;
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

@WebMvcTest(controllers = CollectionController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class CollectionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CollectionService collectionService;

    @Test
    void createReturns201() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(collectionService.create(eq("alice"), any())).thenReturn(
                new CollectionResponse(1L, "Reading List", false, LocalDateTime.now()));

        mockMvc.perform(post("/api/collections")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new CollectionCreateRequest("Reading List"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Reading List"));
    }

    @Test
    void createRejectsBlankName() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(post("/api/collections")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new CollectionCreateRequest(""))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listMineReturnsPage() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        Page<CollectionResponse> page = new PageImpl<>(List.of(
                new CollectionResponse(1L, "Favorites", true, LocalDateTime.now())));
        when(collectionService.listMine(eq("alice"), any())).thenReturn(page);

        mockMvc.perform(get("/api/collections/mine").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Favorites"));
    }

    @Test
    void getByIdReturnsCollection() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(collectionService.getById(1L, "alice")).thenReturn(
                new CollectionResponse(1L, "Favorites", true, LocalDateTime.now()));

        mockMvc.perform(get("/api/collections/1").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isDefault").value(true));
    }

    @Test
    void updateReturnsUpdatedCollection() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(collectionService.update(eq(1L), eq("alice"), any())).thenReturn(
                new CollectionResponse(1L, "New name", false, LocalDateTime.now()));

        mockMvc.perform(patch("/api/collections/1")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new CollectionUpdateRequest("New name"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New name"));
    }

    @Test
    void deleteReturns204() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(delete("/api/collections/1").principal(authentication))
                .andExpect(status().isNoContent());
    }

    @Test
    void addArticleReturns204() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(post("/api/collections/1/articles/9").principal(authentication))
                .andExpect(status().isNoContent());
    }

    @Test
    void removeArticleReturns204() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(delete("/api/collections/1/articles/9").principal(authentication))
                .andExpect(status().isNoContent());
    }

    @Test
    void listArticlesReturnsSavedArticles() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(collectionService.listArticles(1L, "alice")).thenReturn(List.of(
                new ArticleSummaryResponse(9L, "Title", "title", null, null, ArticleStatus.PUBLISHED,
                        2L, "bob", null, null, Set.of(), null, LocalDateTime.now(), LocalDateTime.now())));

        mockMvc.perform(get("/api/collections/1/articles").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Title"));
    }
}
