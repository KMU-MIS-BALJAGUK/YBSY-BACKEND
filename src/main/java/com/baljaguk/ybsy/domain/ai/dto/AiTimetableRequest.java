package com.baljaguk.ybsy.domain.ai.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

/** POST /ai/timetable. 글과 캡처 중 하나는 있어야 하고, 둘 다 보내도 된다. */
public record AiTimetableRequest(
        @Schema(description = "시간표에서 복사한 글. 앞뒤 공백을 빼고 4,000자까지", example = "자료구조 월3 수3 3학점")
        @Size(max = 4000, message = "시간표 글은 4000자까지 넣을 수 있어요.")
        String text,

        @Schema(description = "시간표 캡처")
        @Valid
        AiImageRequest image
) {

    public AiTimetableRequest {
        if (text != null) text = text.strip();
    }

    public boolean hasText() {
        return text != null && !text.isEmpty();
    }

    @Schema(hidden = true)
    @AssertTrue(message = "시간표를 붙여 넣거나 캡처를 올려 주세요.")
    public boolean isTextOrImagePresent() {
        return hasText() || image != null;
    }
}
