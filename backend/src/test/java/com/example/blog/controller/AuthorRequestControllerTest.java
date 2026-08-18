package com.example.blog.controller;

import com.example.blog.dto.AuthorRequestCreateRequest;
import com.example.blog.dto.AuthorRequestResponse;
import com.example.blog.security.JwtAuthenticationFilter;
import com.example.blog.service.AuthorRequestService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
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

@WebMvcTest(controllers = AuthorRequestController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class AuthorRequestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthorRequestService authorRequestService;

    @Test
    void submitReturns201() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(authorRequestService.submit(eq("alice"), any())).thenReturn(
                new AuthorRequestResponse(1L, "alice", "PENDING", "motivation", LocalDateTime.now(), null));

        mockMvc.perform(post("/api/author-requests")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new AuthorRequestCreateRequest("motivation"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void submitRejectsBlankMotivation() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(post("/api/author-requests")
                        .principal(authentication)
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
        var authentication = new UsernamePasswordAuthenticationToken("admin", null, List.of());
        when(authorRequestService.approve(1L, "admin")).thenReturn(
                new AuthorRequestResponse(1L, "alice", "APPROVED", "motivation", LocalDateTime.now(), LocalDateTime.now()));

        mockMvc.perform(patch("/api/author-requests/1/approve")
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void rejectReturnsUpdatedRequest() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("admin", null, List.of());
        when(authorRequestService.reject(1L, "admin")).thenReturn(
                new AuthorRequestResponse(1L, "alice", "REJECTED", "motivation", LocalDateTime.now(), LocalDateTime.now()));

        mockMvc.perform(patch("/api/author-requests/1/reject")
                        .principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
    }
}
