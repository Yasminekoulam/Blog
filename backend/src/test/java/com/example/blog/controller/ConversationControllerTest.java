package com.example.blog.controller;

import com.example.blog.dto.ConversationResponse;
import com.example.blog.dto.StartConversationRequest;
import com.example.blog.security.JwtAuthenticationFilter;
import com.example.blog.service.ConversationService;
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

@WebMvcTest(controllers = ConversationController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class ConversationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ConversationService conversationService;

    @Test
    void startOrGetReturns201() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(conversationService.startOrGet(eq("alice"), any())).thenReturn(
                new ConversationResponse(1L, "bob", LocalDateTime.now(), null));

        mockMvc.perform(post("/api/conversations")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new StartConversationRequest("bob"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.otherParticipantUsername").value("bob"));
    }

    @Test
    void startOrGetRejectsBlankRecipient() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(post("/api/conversations")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new StartConversationRequest(""))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listMineReturnsPage() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        Page<ConversationResponse> page = new PageImpl<>(List.of(
                new ConversationResponse(1L, "bob", LocalDateTime.now(), null)));
        when(conversationService.listMine(eq("alice"), any())).thenReturn(page);

        mockMvc.perform(get("/api/conversations/mine").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].otherParticipantUsername").value("bob"));
    }
}
