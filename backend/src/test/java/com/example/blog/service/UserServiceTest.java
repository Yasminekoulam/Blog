package com.example.blog.service;

import com.example.blog.dto.UserUpdateRequest;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.UserMapper;
import com.example.blog.model.User;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private UserMapper userMapper;

    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(userRepository, userMapper);
    }

    @Test
    void updateProfileAppliesOnlyProvidedFields() {
        User user = new User();
        user.setUsername("alice");
        user.setBio("Old bio");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(userMapper.toResponse(user)).thenReturn(null);

        service.updateProfile("alice", new UserUpdateRequest("New Name", null, null));

        assertThat(user.getDisplayName()).isEqualTo("New Name");
        assertThat(user.getBio()).isEqualTo("Old bio");
    }

    @Test
    void updateProfileRejectsUnknownUser() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateProfile("ghost", new UserUpdateRequest("x", null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
