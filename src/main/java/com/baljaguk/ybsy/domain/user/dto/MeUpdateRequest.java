package com.baljaguk.ybsy.domain.user.dto;

import com.baljaguk.ybsy.domain.user.entity.Profile;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

/**
 * PATCH /me. 보낸 칸만 바꾼다. 칸을 빼거나 null 이면 그대로 둔다.
 * (학기 설정은 B 의 semesters 쪽으로 옮겨질 예정이라 아직 여기 없다. docs/MIGRATION.md 2장 A)
 */
public record MeUpdateRequest(
        @Schema(description = "표시 이름 (40자 이하). 빈 문자열을 보내면 이름을 지운다", nullable = true)
        @Size(max = Profile.DISPLAY_NAME_MAX_LENGTH)
        String displayName,

        @Schema(description = "개인정보 수집·이용 동의. true 만 보낼 수 있다. 동의 시각은 서버가 처음 한 번만 기록한다",
                nullable = true)
        @AssertTrue(message = "동의는 철회할 수 없습니다. true 만 보낼 수 있습니다.") // null 은 통과 (= 바꾸지 않음)
        Boolean privacyAgreed
) {
}
