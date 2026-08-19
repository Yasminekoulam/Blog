package com.example.blog.controller;

import com.example.blog.dto.LikeSummaryResponse;
import com.example.blog.security.JwtAuthenticationFilter;
import com.example.blog.service.LikeService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = LikeController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class LikeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LikeService likeService;

    @Test
    void likeReturns204() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(post("/api/articles/1/like").principal(authentication))
                .andExpect(status().isNoContent());
    }

    @Test
    void unlikeReturns204() throws Exception {
        var authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());

        mockMvc.perform(delete("/api/articles/1/like").principal(authentication))
                .andExpect(status().isNoContent());
    }

    @Test
    void getSummaryReturnsCountAndLikedFlag() throws Exception {
        when(likeService.getSummary(eq(1L), any())).thenReturn(new LikeSummaryResponse(5, true));

        mockMvc.perform(get("/api/articles/1/likes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(5))
                .andExpect(jsonPath("$.likedByCaller").value(true));
    }
}
