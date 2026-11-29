package com.baljaguk.ybsy.domain.auth.dto;

import com.baljaguk.ybsy.domain.user.entity.Profile;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 데모 로그인 (local·dev 전용). */
public record DemoLoginRequest(
        @Schema(description = "데모 계정 이메일. @hakgi.test 로 끝나야 한다. 없으면 새로 만든다", example = "demo1@hakgi.test")
        @NotBlank
        @Size(max = 320)
        @Pattern(regexp = "^[A-Za-z0-9._+-]+@hakgi\\.test$", message = "데모 계정은 @hakgi.test 이메일만 쓸 수 있습니다.")
        String email,

        @Schema(description = "처음 만들 때 쓸 표시 이름 (선택). 이미 있는 계정이면 무시한다", example = "김예보", nullable = true)
        @Size(max = Profile.DISPLAY_NAME_MAX_LENGTH)
        String displayName
) {
}
