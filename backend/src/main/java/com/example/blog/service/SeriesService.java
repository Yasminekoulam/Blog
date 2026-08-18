package com.example.blog.service;

import com.example.blog.dto.SeriesCreateRequest;
import com.example.blog.dto.SeriesResponse;
import com.example.blog.dto.SeriesUpdateRequest;
import com.example.blog.exception.ResourceNotFoundException;
import com.example.blog.mapper.SeriesMapper;
import com.example.blog.model.Series;
import com.example.blog.model.User;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.SeriesRepository;
import com.example.blog.repository.UserRepository;
import com.example.blog.util.SlugGenerator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SeriesService {

    private final SeriesRepository seriesRepository;
    private final UserRepository userRepository;
    private final SeriesMapper seriesMapper;

    public SeriesService(SeriesRepository seriesRepository, UserRepository userRepository, SeriesMapper seriesMapper) {
        this.seriesRepository = seriesRepository;
        this.userRepository = userRepository;
        this.seriesMapper = seriesMapper;
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR')")
    public SeriesResponse create(String username, SeriesCreateRequest request) {
        User author = findUserOrThrow(username);

        Series series = new Series();
        series.setTitle(request.title());
        series.setDescription(request.description());
        series.setAuthor(author);
        series.setSlug(SlugGenerator.generateUnique(request.title(), seriesRepository::existsBySlug));

        seriesRepository.save(series);
        return seriesMapper.toResponse(series);
    }

    @PreAuthorize("hasRole('AUTHOR')")
    public Page<SeriesResponse> listMine(String username, Pageable pageable) {
        User author = findUserOrThrow(username);
        return seriesRepository.findByAuthorId(author.getId(), pageable)
                .map(seriesMapper::toResponse);
    }

    @PreAuthorize("hasRole('AUTHOR') or hasRole('ADMIN')")
    public SeriesResponse getById(Long id, String username) {
        Series series = findSeriesOrThrow(id);
        requireOwnerOrAdmin(series, findUserOrThrow(username));
        return seriesMapper.toResponse(series);
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR')")
    public SeriesResponse update(Long id, String username, SeriesUpdateRequest request) {
        Series series = findSeriesOrThrow(id);
        requireOwner(series, findUserOrThrow(username));

        if (request.title() != null) {
            series.setTitle(request.title());
        }
        if (request.description() != null) {
            series.setDescription(request.description());
        }

        seriesRepository.save(series);
        return seriesMapper.toResponse(series);
    }

    @Transactional
    @PreAuthorize("hasRole('AUTHOR')")
    public void delete(Long id, String username) {
        Series series = findSeriesOrThrow(id);
        requireOwner(series, findUserOrThrow(username));
        seriesRepository.delete(series);
    }

    private void requireOwner(Series series, User requester) {
        if (!series.getAuthor().getId().equals(requester.getId())) {
            throw new AccessDeniedException("You do not own this series");
        }
    }

    private void requireOwnerOrAdmin(Series series, User requester) {
        if (requester.getRole() != Role.ADMIN && !series.getAuthor().getId().equals(requester.getId())) {
            throw new AccessDeniedException("You do not own this series");
        }
    }

    private User findUserOrThrow(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    private Series findSeriesOrThrow(Long id) {
        return seriesRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Series not found: " + id));
    }
}
