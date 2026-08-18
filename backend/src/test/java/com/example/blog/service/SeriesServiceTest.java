package com.example.blog.service;

import com.example.blog.dto.SeriesCreateRequest;
import com.example.blog.dto.SeriesUpdateRequest;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.SeriesMapper;
import com.example.blog.model.Series;
import com.example.blog.model.User;
import com.example.blog.repository.SeriesRepository;
import com.example.blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SeriesServiceTest {

    @Mock private SeriesRepository seriesRepository;
    @Mock private UserRepository userRepository;
    @Mock private SeriesMapper seriesMapper;

    private SeriesService service;

    @BeforeEach
    void setUp() {
        service = new SeriesService(seriesRepository, userRepository, seriesMapper);
    }

    @Test
    void createGeneratesSlugAndSavesOwnedByCaller() {
        User author = new User();
        author.setId(1L);
        author.setUsername("alice");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(author));
        when(seriesRepository.existsBySlug("chapters-of-my-life")).thenReturn(false);
        when(seriesMapper.toResponse(any())).thenReturn(null);

        service.create("alice", new SeriesCreateRequest("Chapters of My Life", "desc"));

        verify(seriesRepository).save(argThat(series ->
                series.getSlug().equals("chapters-of-my-life")
                        && series.getAuthor() == author
                        && series.getTitle().equals("Chapters of My Life")));
    }

    @Test
    void getByIdRejectsNonOwnerNonAdmin() {
        User owner = new User();
        owner.setId(1L);
        User stranger = new User();
        stranger.setId(2L);
        stranger.setUsername("mallory");
        Series series = new Series();
        series.setId(5L);
        series.setAuthor(owner);
        when(seriesRepository.findById(5L)).thenReturn(Optional.of(series));
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));

        assertThatThrownBy(() -> service.getById(5L, "mallory"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void updateRejectsNonOwner() {
        User owner = new User();
        owner.setId(1L);
        User stranger = new User();
        stranger.setId(2L);
        stranger.setUsername("mallory");
        Series series = new Series();
        series.setId(5L);
        series.setAuthor(owner);
        when(seriesRepository.findById(5L)).thenReturn(Optional.of(series));
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));

        assertThatThrownBy(() -> service.update(5L, "mallory", new SeriesUpdateRequest("New title", null)))
                .isInstanceOf(AccessDeniedException.class);
        verify(seriesRepository, never()).save(any());
    }

    @Test
    void updateAppliesOnlyNonNullFields() {
        User owner = new User();
        owner.setId(1L);
        owner.setUsername("alice");
        Series series = new Series();
        series.setId(5L);
        series.setAuthor(owner);
        series.setTitle("Old title");
        series.setDescription("Old desc");
        when(seriesRepository.findById(5L)).thenReturn(Optional.of(series));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(owner));
        when(seriesMapper.toResponse(any())).thenReturn(null);

        service.update(5L, "alice", new SeriesUpdateRequest("New title", null));

        assertThat(series.getTitle()).isEqualTo("New title");
        assertThat(series.getDescription()).isEqualTo("Old desc");
    }

    @Test
    void deleteRejectsNonOwner() {
        User owner = new User();
        owner.setId(1L);
        User stranger = new User();
        stranger.setId(2L);
        stranger.setUsername("mallory");
        Series series = new Series();
        series.setId(5L);
        series.setAuthor(owner);
        when(seriesRepository.findById(5L)).thenReturn(Optional.of(series));
        when(userRepository.findByUsername("mallory")).thenReturn(Optional.of(stranger));

        assertThatThrownBy(() -> service.delete(5L, "mallory"))
                .isInstanceOf(AccessDeniedException.class);
        verify(seriesRepository, never()).delete(any());
    }

    @Test
    void deleteRejectsUnknownSeries() {
        when(seriesRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(99L, "alice"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
