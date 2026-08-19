package com.example.blog.config;

import com.example.blog.model.ArticleCollection;
import com.example.blog.model.User;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.ArticleCollectionRepository;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapRunnerTest {

    @Mock private UserRepository userRepository;
    @Mock private ArticleCollectionRepository articleCollectionRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private AdminBootstrapRunner runner;

    @BeforeEach
    void setUp() {
        runner = new AdminBootstrapRunner(
                userRepository, articleCollectionRepository, passwordEncoder,
                "admin", "admin@example.com", "Admin123!");
    }

    @Test
    void skipsWhenAnAdminAlreadyExists() throws Exception {
        when(userRepository.existsByRole(Role.ADMIN)).thenReturn(true);

        runner.run(null);

        verify(userRepository, never()).save(any());
    }

    @Test
    void skipsWhenConfiguredUsernameIsAlreadyTaken() throws Exception {
        when(userRepository.existsByRole(Role.ADMIN)).thenReturn(false);
        when(userRepository.existsByUsername("admin")).thenReturn(true);

        runner.run(null);

        verify(userRepository, never()).save(any());
    }

    @Test
    void skipsWhenConfiguredEmailIsAlreadyTaken() throws Exception {
        when(userRepository.existsByRole(Role.ADMIN)).thenReturn(false);
        when(userRepository.existsByUsername("admin")).thenReturn(false);
        when(userRepository.existsByEmail("admin@example.com")).thenReturn(true);

        runner.run(null);

        verify(userRepository, never()).save(any());
    }

    @Test
    void createsAdminWithHashedPasswordAndDefaultFavoritesWhenNoneExists() throws Exception {
        when(userRepository.existsByRole(Role.ADMIN)).thenReturn(false);
        when(userRepository.existsByUsername("admin")).thenReturn(false);
        when(userRepository.existsByEmail("admin@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Admin123!")).thenReturn("hashed-password");

        runner.run(null);

        verify(userRepository).save(argThat((User user) ->
                user.getUsername().equals("admin")
                        && user.getEmail().equals("admin@example.com")
                        && user.getPassword().equals("hashed-password")
                        && user.getRole() == Role.ADMIN
                        && user.isEnabled()));
        verify(articleCollectionRepository).save(argThat((ArticleCollection collection) ->
                collection.getName().equals("Favorites") && collection.isDefault()));
    }
}
