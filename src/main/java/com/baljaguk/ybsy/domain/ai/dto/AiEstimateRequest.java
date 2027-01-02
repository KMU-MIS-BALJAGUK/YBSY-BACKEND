package com.baljaguk.ybsy.domain.ai.dto;

import com.baljaguk.ybsy.domain.plan.entity.PlanType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** POST /ai/estimate. type·title·credits 는 kind 가 plan 일 때만 쓴다. */
public record AiEstimateRequest(
        @Schema(description = "추천 종류", allowableValues = {"plan", "available"}, example = "plan")
        @NotNull(message = "추천 종류를 고르세요.")
        AiEstimateKind kind,

        @Schema(description = "계획 유형. plan 이면 필수", allowableValues = {"class", "activity", "project", "custom"}, example = "class")
        PlanType type,

        @Schema(description = "계획 이름. 30자가 넘으면 앞 30자만 쓴다", example = "자료구조")
        String title,

        @Schema(description = "학점 (1~12). 수업일 때만 쓴다", example = "3")
        Integer credits,

        @Schema(description = "상황 설명. 앞뒤 공백을 빼고 5~300자", example = "매주 과제가 있고 팀플 발표가 한 번 있어요")
        @NotNull(message = "5자 이상 설명해 주세요.")
        @Size(min = 5, message = "5자 이상 설명해 주세요.")
        @Size(max = 300, message = "설명은 300자까지 쓸 수 있어요.")
        String description
) {

    private static final int MAX_TITLE = 30;

    public AiEstimateRequest {
        if (description != null) description = description.strip();
        if (title != null) {
            title = title.strip();
            if (title.length() > MAX_TITLE) title = title.substring(0, MAX_TITLE);
        }
    }

    @Schema(hidden = true)
    @AssertTrue(message = "계획 유형을 고르세요.")
    public boolean isTypePresentForPlan() {
        return kind != AiEstimateKind.PLAN || type != null;
    }

    @Schema(hidden = true)
    @AssertTrue(message = "학점은 1~12 사이로 입력하세요.")
    public boolean isCreditsInRange() {
        return kind != AiEstimateKind.PLAN || type != PlanType.CLASS || credits == null || (credits >= 1 && credits <= 12);
    }
}
