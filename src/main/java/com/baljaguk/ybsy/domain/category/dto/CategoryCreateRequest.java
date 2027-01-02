package com.baljaguk.ybsy.domain.category.dto;

import com.baljaguk.ybsy.domain.category.entity.PlanCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** POST /categories. */
public record CategoryCreateRequest(
        @Schema(description = "유형 이름. 앞뒤 공백을 빼고 1~10자", example = "알바")
        @NotBlank(message = "유형 이름은 1~10자로 써 주세요.")
        @Size(max = PlanCategory.MAX_NAME_LENGTH, message = "유형 이름은 1~10자로 써 주세요.")
        String name
) {
    public CategoryCreateRequest {
        if (name != null) name = name.strip();
    }
}
