package com.example.blog.mapper;

import com.example.blog.model.User;
import com.example.blog.model.enums.Role;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class UserMapperTest {

    @Test
    void mapsAllFieldsToResponse() {
        User user = new User();
        user.setId(1L);
        user.setUsername("alice");
        user.setEmail("alice@example.com");
        user.setRole(Role.READER);
        user.setDisplayName("Alice A.");
        user.setBio("Writer of things.");
        user.setAvatarUrl("https://example.com/avatar.png");
        LocalDateTime createdAt = LocalDateTime.of(2026, 1, 1, 10, 0);
        user.setCreatedAt(createdAt);
        UserMapper mapper = new UserMapper();

        var response = mapper.toResponse(user);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.username()).isEqualTo("alice");
        assertThat(response.email()).isEqualTo("alice@example.com");
        assertThat(response.role()).isEqualTo("READER");
        assertThat(response.displayName()).isEqualTo("Alice A.");
        assertThat(response.bio()).isEqualTo("Writer of things.");
        assertThat(response.avatarUrl()).isEqualTo("https://example.com/avatar.png");
        assertThat(response.createdAt()).isEqualTo(createdAt);
    }
}
