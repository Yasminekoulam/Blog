package com.example.blog.controller;

import com.example.blog.dto.MessageCreateRequest;
import com.example.blog.dto.MessageResponse;
import com.example.blog.security.JwtAuthenticationFilter;
import com.example.blog.service.MessageService;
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

@WebMvcTest(controllers = MessageController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class MessageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private MessageService messageService;

    @Test
    void sendReturns201() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(messageService.send(eq(5L), eq("alice"), any())).thenReturn(
                new MessageResponse(1L, 5L, 2L, "alice", "hello", LocalDateTime.now()));

        mockMvc.perform(post("/api/conversations/5/messages")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new MessageCreateRequest("hello"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content").value("hello"));
    }

    @Test
    void sendRejectsBlankContent() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(post("/api/conversations/5/messages")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new MessageCreateRequest(""))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listReturnsPage() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(messageService.list(eq(5L), eq("alice"), any())).thenReturn(new PageImpl<>(List.of(
                new MessageResponse(1L, 5L, 2L, "alice", "hello", LocalDateTime.now()))));

        mockMvc.perform(get("/api/conversations/5/messages").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].content").value("hello"));
    }
}
