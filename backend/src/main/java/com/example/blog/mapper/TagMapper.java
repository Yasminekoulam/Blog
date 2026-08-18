package com.example.blog.mapper;

import com.example.blog.dto.TagResponse;
import com.example.blog.model.Tag;
import org.springframework.stereotype.Component;

@Component
public class TagMapper {

    public TagResponse toResponse(Tag tag) {
        return new TagResponse(tag.getId(), tag.getName());
    }
}
