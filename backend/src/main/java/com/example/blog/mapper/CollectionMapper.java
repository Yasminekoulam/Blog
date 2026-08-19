package com.example.blog.mapper;

import com.example.blog.dto.CollectionResponse;
import com.example.blog.model.ArticleCollection;
import org.springframework.stereotype.Component;

@Component
public class CollectionMapper {

    public CollectionResponse toResponse(ArticleCollection collection) {
        return new CollectionResponse(
                collection.getId(), collection.getName(), collection.isDefault(), collection.getCreatedAt());
    }
}
