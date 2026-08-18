package com.example.blog.controller;

import com.example.blog.dto.UserResponse;
import com.example.blog.dto.UserUpdateRequest;
import com.example.blog.mapper.UserMapper;
import com.example.blog.model.User;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.UserRepository;
import com.example.blog.security.JwtAuthenticationFilter;
import com.example.blog.service.UserService;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = UserController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private UserMapper userMapper;

    @MockitoBean
    private UserService userService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void meReturnsCurrentUser() throws Exception {
        User user = new User();
        user.setId(1L);
        user.setUsername("alice");
        user.setRole(Role.READER);
        Authentication authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(userMapper.toResponse(user)).thenReturn(
                new UserResponse(1L, "alice", "alice@example.com", "READER", null, null, null, LocalDateTime.now()));

        mockMvc.perform(get("/api/users/me").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"));
    }

    @Test
    void meReturns404WhenUserMissing() throws Exception {
        Authentication authentication = new UsernamePasswordAuthenticationToken("ghost", null, List.of());
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/users/me").principal(authentication))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateMeReturnsUpdatedProfile() throws Exception {
        Authentication authentication = new UsernamePasswordAuthenticationToken("alice", null, List.of());
        when(userService.updateProfile(eq("alice"), any())).thenReturn(
                new UserResponse(1L, "alice", "alice@example.com", "READER", "New Name", null, null, LocalDateTime.now()));

        mockMvc.perform(patch("/api/users/me")
                        .principal(authentication)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new UserUpdateRequest("New Name", null, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("New Name"));
    }
}
