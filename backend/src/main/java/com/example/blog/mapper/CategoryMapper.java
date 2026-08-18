package com.example.blog.mapper;

import com.example.blog.dto.CategoryResponse;
import com.example.blog.model.Category;
import org.springframework.stereotype.Component;

@Component
public class CategoryMapper {

    public CategoryResponse toResponse(Category category) {
        return new CategoryResponse(category.getId(), category.getName());
    }
}
