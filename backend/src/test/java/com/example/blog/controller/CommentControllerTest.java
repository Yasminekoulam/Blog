package com.example.blog.controller;

import com.example.blog.dto.CommentCreateRequest;
import com.example.blog.dto.CommentResponse;
import com.example.blog.security.JwtAuthenticationFilter;
import com.example.blog.service.CommentService;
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

@WebMvcTest(controllers = CommentController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class CommentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CommentService commentService;

    @Test
    void createReturns201() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(commentService.create(eq(1L), eq("alice"), any())).thenReturn(
                new CommentResponse(10L, "Nice post", 2L, "alice", LocalDateTime.now()));

        mockMvc.perform(post("/api/articles/1/comments")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new CommentCreateRequest("Nice post"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content").value("Nice post"));
    }

    @Test
    void createRejectsBlankContent() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(post("/api/articles/1/comments")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new CommentCreateRequest(""))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listReturnsPageWithoutAuth() throws Exception {
        when(commentService.list(eq(1L), any())).thenReturn(new PageImpl<>(List.of(
                new CommentResponse(10L, "Nice post", 2L, "alice", LocalDateTime.now()))));

        mockMvc.perform(get("/api/articles/1/comments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].content").value("Nice post"));
    }

    @Test
    void deleteReturns204() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(delete("/api/articles/1/comments/10").principal(authentication))
                .andExpect(status().isNoContent());
    }
}
