package com.baljaguk.ybsy.domain.category.dto;

import com.baljaguk.ybsy.domain.category.entity.PlanCategory;

public record CategoryResponse(Long id, String name) {

    public static CategoryResponse from(PlanCategory category) {
        return new CategoryResponse(category.getId(), category.getName());
    }
}
