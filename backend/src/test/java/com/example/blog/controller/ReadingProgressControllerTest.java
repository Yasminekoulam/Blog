package com.example.blog.controller;

import com.example.blog.dto.ReadingProgressHeartbeatRequest;
import com.example.blog.dto.ReadingProgressResponse;
import com.example.blog.security.JwtAuthenticationFilter;
import com.example.blog.service.ReadingProgressService;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = ReadingProgressController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class ReadingProgressControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ReadingProgressService readingProgressService;

    @Test
    void heartbeatReturns204() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(post("/api/articles/1/reading-progress")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new ReadingProgressHeartbeatRequest(10, 50))))
                .andExpect(status().isNoContent());
    }

    @Test
    void heartbeatRejectsNegativeSeconds() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(post("/api/articles/1/reading-progress")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new ReadingProgressHeartbeatRequest(-1, 50))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void heartbeatRejectsPercentOver100() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(post("/api/articles/1/reading-progress")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new ReadingProgressHeartbeatRequest(10, 101))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getMineReturnsProgress() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(readingProgressService.getMine(eq(1L), eq("alice"))).thenReturn(
                new ReadingProgressResponse(1L, 120, 75, false));

        mockMvc.perform(get("/api/articles/1/reading-progress/mine").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secondsSpent").value(120))
                .andExpect(jsonPath("$.lastPositionPercent").value(75));
    }
}
