package com.baljaguk.ybsy.domain.category.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PlanCategoryCreateRequest(
        @NotBlank @Size(min = 1, max = 10) String name) {
}
