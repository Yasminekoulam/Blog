package com.example.blog.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record ReadingProgressHeartbeatRequest(
        @Min(0) int secondsDelta,
        @Min(0) @Max(100) int positionPercent) {
}
