package com.example.blog.mapper;

import com.example.blog.dto.SeriesResponse;
import com.example.blog.model.Series;
import org.springframework.stereotype.Component;

@Component
public class SeriesMapper {

    public SeriesResponse toResponse(Series series) {
        return new SeriesResponse(
                series.getId(),
                series.getTitle(),
                series.getSlug(),
                series.getDescription(),
                series.getAuthor().getId(),
                series.getCreatedAt());
    }
}
