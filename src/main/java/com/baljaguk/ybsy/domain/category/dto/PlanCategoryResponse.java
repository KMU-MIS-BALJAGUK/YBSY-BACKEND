package com.baljaguk.ybsy.domain.category.dto;

import com.baljaguk.ybsy.domain.category.entity.PlanCategory;
import java.time.Instant;

public record PlanCategoryResponse(Long id, String name, Instant createdAt) {

    public static PlanCategoryResponse from(PlanCategory category) {
        return new PlanCategoryResponse(category.getId(), category.getName(), category.getCreatedAt());
    }
}
