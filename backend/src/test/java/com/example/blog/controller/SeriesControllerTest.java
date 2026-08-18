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
